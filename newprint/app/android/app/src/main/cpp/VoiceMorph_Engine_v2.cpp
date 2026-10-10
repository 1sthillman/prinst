// ============================================================
// VoiceMorph_Engine_v2.cpp
// 
// TarsosDSP çakışması çözümü:
//   TarsosDSP kendi AudioDispatcher'ını açar (mikrofon okur)
//   C++ engine sadece OUTPUT stream açar
//   TarsosDSP işlenmiş sesi → JNI üzerinden C++'a aktarır
//   C++ → DSP zinciri → hoparlör
//
// Bu tasarımda iki ayrı mikrofon stream yoktur.
// ============================================================

#include <jni.h>
#include <oboe/Oboe.h>
#include <android/log.h>
#include <cmath>
#include <cstring>
#include <vector>
#include <atomic>
#include <memory>
#include <algorithm>

#define LOG_TAG "VoiceMorph"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static constexpr int   kSR      = 48000;
static constexpr int   kFrames  = 1024;   // 🎵 Daha büyük = çok daha az kesinti
static constexpr float kPI      = 3.14159265f;
static constexpr float kTwoPi   = 6.28318530f;
static constexpr float kInvSR   = 1.0f / kSR;

// ── Parametreler ─────────────────────────────────────────────
struct Params {
    std::atomic<float> robotize   {0.0f};
    std::atomic<float> distortion {0.0f};
    std::atomic<float> reverb     {0.0f};
    std::atomic<float> echoAmt    {0.0f};
    std::atomic<float> bitcrush   {0.0f};
    std::atomic<float> chorus     {0.0f};
    std::atomic<float> eqLow      {1.0f};
    std::atomic<float> eqLowMid   {1.0f};
    std::atomic<float> eqMid      {1.0f};
    std::atomic<float> eqHiMid    {1.0f};
    std::atomic<float> eqHigh     {1.0f};
    std::atomic<float> inputGain  {1.0f};
    std::atomic<float> outputGain {0.85f};
    std::atomic<float> noiseGate  {0.003f};  // 🎵 Çok düşük - sadece gerçek gürültü
    std::atomic<bool>  active     {false};
};

// ============================================================
// Biquad filtre
// ============================================================
struct Biquad {
    float b0=1,b1=0,b2=0,a1=0,a2=0,s1=0,s2=0;

    inline float tick(float x) {
        float y = b0*x + s1;
        s1 = b1*x - a1*y + s2;
        s2 = b2*x - a2*y;
        return y;
    }

    void setLP(float fc, float q) {
        float w=kTwoPi*fc*kInvSR, cw=cosf(w), sw=sinf(w);
        float al=sw/(2.0f*q), a0r=1.0f/(1.0f+al);
        b0=(1.0f-cw)*0.5f*a0r; b1=(1.0f-cw)*a0r; b2=b0;
        a1=-2.0f*cw*a0r; a2=(1.0f-al)*a0r;
    }
    void setHP(float fc, float q) {
        float w=kTwoPi*fc*kInvSR, cw=cosf(w), sw=sinf(w);
        float al=sw/(2.0f*q), a0r=1.0f/(1.0f+al);
        b0=(1.0f+cw)*0.5f*a0r; b1=-(1.0f+cw)*a0r; b2=b0;
        a1=-2.0f*cw*a0r; a2=(1.0f-al)*a0r;
    }
    void setBP(float fc, float bw) {
        float w=kTwoPi*fc*kInvSR, sw=sinf(w), cw=cosf(w);
        float q=fc/(bw+1e-6f), al=sw/(2.0f*q), a0r=1.0f/(1.0f+al);
        b0=sw*0.5f*a0r; b1=0.0f; b2=-b0;
        a1=-2.0f*cw*a0r; a2=(1.0f-al)*a0r;
    }
    void setPeak(float fc, float g, float q) {
        float A=sqrtf(g), w=kTwoPi*fc*kInvSR, cw=cosf(w), sw=sinf(w);
        float al=sw/(2.0f*q), a0r=1.0f/(1.0f+al/A);
        b0=(1.0f+al*A)*a0r; b1=-2.0f*cw*a0r; b2=(1.0f-al*A)*a0r;
        a1=b1; a2=(1.0f-al/A)*a0r;
    }
    void setLoShelf(float fc, float g) {
        float A=sqrtf(g), w=kTwoPi*fc*kInvSR, cw=cosf(w), sw=sinf(w);
        float bt=sqrtf(A)*sw;
        float a0r=1.0f/((A+1)+(A-1)*cw+bt);
        b0=A*((A+1)-(A-1)*cw+bt)*a0r;
        b1=2.0f*A*((A-1)-(A+1)*cw)*a0r;
        b2=A*((A+1)-(A-1)*cw-bt)*a0r;
        a1=-2.0f*((A-1)+(A+1)*cw)*a0r;
        a2=((A+1)+(A-1)*cw-bt)*a0r;
    }
    void setHiShelf(float fc, float g) {
        float A=sqrtf(g), w=kTwoPi*fc*kInvSR, cw=cosf(w), sw=sinf(w);
        float bt=sqrtf(A)*sw;
        float a0r=1.0f/((A+1)-(A-1)*cw+bt);
        b0=A*((A+1)+(A-1)*cw+bt)*a0r;
        b1=-2.0f*A*((A-1)+(A+1)*cw)*a0r;
        b2=A*((A+1)+(A-1)*cw-bt)*a0r;
        a1=2.0f*((A-1)-(A+1)*cw)*a0r;
        a2=((A+1)-(A-1)*cw-bt)*a0r;
    }
    void reset() { s1=s2=0.0f; }
};

// ── DC Blocker ────────────────────────────────────────────────
class DCBlocker {
    float x1=0,y1=0;
public:
    inline float tick(float x) { y1=x-x1+0.9975f*y1; x1=x; return y1; }
    void block(float* b,int n){for(int i=0;i<n;i++)b[i]=tick(b[i]);}
};

// ── Noise Gate ────────────────────────────────────────────────
// ⚡⚡⚡ DEVRE DIŞI - KELİME KESİNTİSİNE NEDEN OLUYOR ⚡⚡⚡
class NoiseGate {
    float rms=0,gain=1.0f;
public:
    void process(float* b,int n,float thr){
        // ⚡ TAMAMEN DEVRE DIŞI - HİÇBİR ŞEY YAPMA
        // Noise gate ses kesilmesine neden oluyordu
        return;
    }
};

// ── 32-band Vocoder ───────────────────────────────────────────
class Vocoder {
    static constexpr int N=32;
    struct Band {
        Biquad ana,syn;
        float env=0,phase=0,phInc=0,fc=0;
    };
    Band bands[N];
public:
    Vocoder(){
        for(int i=0;i<N;i++){
            float fc=80.0f*powf(16000.0f/80.0f,(float)i/(N-1));
            bands[i].fc=fc;
            bands[i].phInc=kTwoPi*fc*kInvSR;
            bands[i].ana.setBP(fc,fc*0.65f);
            bands[i].syn.setBP(fc,fc*0.65f);
        }
    }
    void reset(){for(auto&b:bands){b.ana.reset();b.syn.reset();b.env=b.phase=0;}}
    void process(float* buf,int n,float amt){
        float out[kFrames*2]={};
        for(int b=0;b<N;b++){
            auto& bd=bands[b];
            for(int i=0;i<n;i++){
                float a=bd.ana.tick(buf[i]);
                float m=fabsf(a);
                bd.env=(m>bd.env)?m*0.85f+bd.env*0.15f:bd.env*0.9975f;
                float c=sinf(bd.phase);
                bd.phase+=bd.phInc;
                if(bd.phase>kTwoPi)bd.phase-=kTwoPi;
                out[i]+=bd.syn.tick(bd.env*c);
            }
        }
        float norm=2.0f/N;
        for(int i=0;i<n;i++)
            buf[i]=buf[i]*(1.0f-amt)+out[i]*norm*amt;
    }
};

// ── Tube Saturation ───────────────────────────────────────────
class TubeSat {
    Biquad preHP,postLP;
    DCBlocker dc;
    static constexpr int LUT=2048;
    float tLUT[LUT];
public:
    TubeSat(){
        preHP.setHP(80.0f,0.707f);
        postLP.setLP(14000.0f,0.707f);
        for(int i=0;i<LUT;i++){
            float x=((float)i/LUT)*8.0f-4.0f;
            tLUT[i]=tanhf(x);
        }
    }
    inline float fTanh(float x){
        if(x<=-4.0f)return -1.0f;
        if(x>=4.0f)return 1.0f;
        int i=(int)((x+4.0f)*(LUT/8.0f));
        i=(i<0)?0:(i>=LUT?LUT-1:i);
        return tLUT[i];
    }
    void reset(){preHP.reset();postLP.reset();dc=DCBlocker();}
    void process(float* buf,int n,float amt){
        float drive=expf(amt*4.6f);
        float makeup=1.0f/(fTanh(drive*0.5f)+1e-6f);
        for(int i=0;i<n;i++){
            float pre=preHP.tick(buf[i]);
            float inp=(pre*0.4f+buf[i]*0.6f)*drive;
            float sat=(inp>=0.0f)?fTanh(inp*0.75f)/0.75f:fTanh(inp*1.20f)/1.20f;
            sat=postLP.tick(dc.tick(sat))*makeup;
            buf[i]=buf[i]*(1.0f-amt)+sat*amt;
        }
    }
};

// ── FDN Reverb ────────────────────────────────────────────────
class FDNReverb {
    static constexpr int N=8, MAX=3200;
    static constexpr int DL[8]={1481,1637,1823,1999,2179,2437,2647,2843};
    float buf[8][3200];
    int   ptr[8];
    float lp[8],fb[8],wet=0;
    static void h8(float v[8]){
        for(int s=1;s<8;s<<=1)
            for(int i=0;i<8;i+=s*2)
                for(int j=i;j<i+s;j++){float a=v[j],b=v[j+s];v[j]=a+b;v[j+s]=a-b;}
        float n=1.0f/2.8284271f;
        for(int i=0;i<8;i++)v[i]*=n;
    }
public:
    FDNReverb(){
        memset(buf,0,sizeof(buf));
        memset(ptr,0,sizeof(ptr));
        memset(lp,0,sizeof(lp));
        for(int i=0;i<N;i++)fb[i]=0.83f+(float)i*0.005f;
    }
    void reset(){memset(buf,0,sizeof(buf));memset(lp,0,sizeof(lp));wet=0;}
    void process(float* data,int n,float w){
        for(int i=0;i<n;i++){
            wet+=( w-wet)*0.002f;
            float v[8];
            for(int d=0;d<N;d++){int rp=ptr[d]-DL[d];if(rp<0)rp+=MAX;v[d]=buf[d][rp];}
            h8(v);
            float sum=0;
            for(int d=0;d<N;d++){
                lp[d]=lp[d]*0.30f+v[d]*0.70f;
                buf[d][ptr[d]]=data[i]*0.25f+lp[d]*fb[d];
                ptr[d]=(ptr[d]+1<MAX)?ptr[d]+1:0;
                sum+=v[d];
            }
            sum/=N;
            data[i]=data[i]*(1.0f-wet*0.65f)+sum*wet*0.35f;
        }
    }
};

// ── Echo ──────────────────────────────────────────────────────
class EchoFx {
    static constexpr int MAX=kSR*3;
    float dBuf[MAX];
    int   wp=0;
    float fbSm=0,wetSm=0,lpSt=0;
public:
    EchoFx(){memset(dBuf,0,sizeof(dBuf));}
    void reset(){memset(dBuf,0,sizeof(dBuf));wp=0;}
    void process(float* buf,int n,float amt){
        float tFb=0.28f+amt*0.44f, tWet=amt*0.55f;
        int dFr=(int)((90.0f+amt*360.0f)*kSR/1000.0f);
        dFr=(dFr<1)?1:(dFr>=MAX?MAX-1:dFr);
        for(int i=0;i<n;i++){
            fbSm+=( tFb-fbSm)*0.002f;
            wetSm+=(tWet-wetSm)*0.002f;
            int rp=wp-dFr; if(rp<0)rp+=MAX;
            float del=dBuf[rp];
            lpSt=lpSt*0.5f+del*0.5f;
            dBuf[wp]=buf[i]+lpSt*fbSm;
            wp=(wp+1<MAX)?wp+1:0;
            buf[i]=buf[i]*(1.0f-wetSm*0.45f)+del*wetSm;
        }
    }
};

// ── Bitcrusher ────────────────────────────────────────────────
class BitcrushFx {
    float held=0,phase=0,lpSt=0;
public:
    void process(float* buf,int n,float amt){
        int bits=(int)(16.0f-amt*13.0f); bits=(bits<2)?2:bits;
        float lvl=powf(2.0f,(float)bits);
        float srr=1.0f+amt*15.0f;
        for(int i=0;i<n;i++){
            lpSt=lpSt*0.45f+buf[i]*0.55f;
            phase+=1.0f/srr;
            if(phase>=1.0f){phase-=1.0f;held=roundf(lpSt*lvl)/lvl;}
            buf[i]=buf[i]*(1.0f-amt)+held*amt;
        }
    }
};

// ── 4-voice Chorus ────────────────────────────────────────────
class ChorusFx {
    static constexpr int MAX=8192,V=4;
    float dBuf[4][8192];
    int   wp[4];
    float lfoPhase[4];
    const float rate[4]={0.80f,1.25f,1.70f,2.15f};
    const float base[4]={0.008f,0.011f,0.015f,0.019f};
public:
    ChorusFx(){
        memset(dBuf,0,sizeof(dBuf));
        memset(wp,0,sizeof(wp));
        for(int v=0;v<V;v++)lfoPhase[v]=v*kTwoPi/V;
    }
    void reset(){memset(dBuf,0,sizeof(dBuf));memset(wp,0,sizeof(wp));}
    void process(float* buf,int n,float amt){
        float wet=amt*0.45f, depth=amt*0.008f*kSR;
        for(int i=0;i<n;i++){
            float out=0;
            for(int v=0;v<V;v++){
                lfoPhase[v]+=kTwoPi*rate[v]*kInvSR;
                if(lfoPhase[v]>kTwoPi)lfoPhase[v]-=kTwoPi;
                float dF=base[v]*kSR+sinf(lfoPhase[v])*depth;
                int d0=(int)dF; float fr=dF-(float)d0;
                int r0=wp[v]-d0; if(r0<0)r0+=MAX;
                int r1=(r0-1+MAX)%MAX;
                out+=dBuf[v][r0]*(1.0f-fr)+dBuf[v][r1]*fr;
                dBuf[v][wp[v]]=buf[i];
                wp[v]=(wp[v]+1<MAX)?wp[v]+1:0;
            }
            buf[i]=buf[i]*(1.0f-wet*0.5f)+(out/V)*wet;
        }
    }
};

// ── 5-band EQ ─────────────────────────────────────────────────
class EQ5 {
    Biquad lo,lm,mi,hm,hi;
    float cLo=-1,cLm=-1,cMi=-1,cHm=-1,cHi=-1;
public:
    EQ5(){rebuild(1,1,1,1,1);}
    void setGains(float lo,float lm,float mi,float hm,float hi){
        bool ch=fabsf(lo-cLo)>0.001f||fabsf(lm-cLm)>0.001f||
                fabsf(mi-cMi)>0.001f||fabsf(hm-cHm)>0.001f||fabsf(hi-cHi)>0.001f;
        if(!ch)return;
        rebuild(lo,lm,mi,hm,hi);
        cLo=lo;cLm=lm;cMi=mi;cHm=hm;cHi=hi;
    }
    void process(float* buf,int n){
        for(int i=0;i<n;i++){
            float x=lo.tick(buf[i]);
            x=lm.tick(x); x=mi.tick(x); x=hm.tick(x);
            buf[i]=hi.tick(x);
        }
    }
private:
    void rebuild(float gl,float glm,float gm,float ghm,float gh){
        lo.setLoShelf(120.0f,gl);
        lm.setPeak(500.0f,glm,1.4f);
        mi.setPeak(2000.0f,gm,1.0f);
        hm.setPeak(5000.0f,ghm,1.2f);
        hi.setHiShelf(8000.0f,gh);
    }
};

// ── Limiter ───────────────────────────────────────────────────
class Limiter {
    float env=0,gainSm=1;
    static constexpr float kThr=0.90f;
public:
    void process(float* buf,int n){
        for(int i=0;i<n;i++){
            float s=buf[i];
            env=(fabsf(s)>env)?fabsf(s):env*0.9996f;
            float tg=(env>kThr)?kThr/env:1.0f;
            float c=(tg<gainSm)?0.05f:0.001f;
            gainSm+=(tg-gainSm)*c;
            float o=s*gainSm;
            buf[i]=(o>1.0f)?1.0f:(o<-1.0f)?-1.0f:o;
        }
    }
};

// ============================================================
// Ring buffer — TarsosDSP (Kotlin) → C++ output callback
// Producer: Kotlin thread (pushAudio JNI call)
// Consumer: Oboe output callback
// ============================================================
class SPSCRing {
    static constexpr int SZ=kSR*6;  // 🎵 6 saniye buffer - DEVASA
    float   data[SZ];
    std::atomic<int> w{0},r{0};
    float lastSample = 0.0f;
public:
    SPSCRing(){memset(data,0,sizeof(data));}

    // Kotlin/TarsosDSP thread'inden çağrılır
    void push(const float* src,int n){
        int wi=w.load(std::memory_order_relaxed);
        for(int i=0;i<n;i++){
            data[wi]=src[i];
            if(i == n-1) lastSample = src[i];
            wi=(wi+1<SZ)?wi+1:0;
        }
        w.store(wi,std::memory_order_release);
    }

    int avail() const {
        int wi=w.load(std::memory_order_acquire);
        int ri=r.load(std::memory_order_relaxed);
        return (wi-ri+SZ)%SZ;
    }

    void pop(float* dst,int n){
        int ri=r.load(std::memory_order_relaxed);
        for(int i=0;i<n;i++){
            dst[i]=data[ri];
            ri=(ri+1<SZ)?ri+1:0;
        }
        r.store(ri,std::memory_order_release);
    }
    
    void fillWithLast(float* dst, int n) {
        for(int i=0; i<n; i++) {
            dst[i] = lastSample * 0.95f;
            lastSample *= 0.95f;
        }
    }
};

// ============================================================
// Ana Engine — sadece OUTPUT stream açar
// ============================================================
class Engine : public oboe::AudioStreamDataCallback {
public:
    Params params;
    SPSCRing ring;

private:
    std::shared_ptr<oboe::AudioStream> outStream;

    Vocoder   vocoder;
    TubeSat   tubeSat;
    FDNReverb fdn;
    EchoFx    echo;
    BitcrushFx bitcrush;
    ChorusFx  chorus;
    EQ5       eq5;
    Limiter   limiter;
    DCBlocker dcBlock;
    NoiseGate gate;
    Biquad    inputHP;

    std::atomic<float> inLvl{0},outLvl{0};
    float procBuf[kFrames*4]={};

public:
    Engine(){ inputHP.setHP(80.0f,0.707f); }

    bool start(){
        oboe::AudioStreamBuilder b;
        b.setDirection(oboe::Direction::Output)
         ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
         ->setSharingMode(oboe::SharingMode::Exclusive)
         ->setFormat(oboe::AudioFormat::Float)
         ->setSampleRate(kSR)
         ->setChannelCount(1)
         ->setFramesPerCallback(kFrames)
         ->setDataCallback(this);

        oboe::Result r=b.openStream(outStream);
        if(r!=oboe::Result::OK){
            LOGE("Output open failed: %s",oboe::convertToText(r));
            return false;
        }
        outStream->requestStart();
        LOGI("Output stream started. Burst=%d",outStream->getFramesPerBurst());
        return true;
    }

    void stop(){
        if(outStream){outStream->requestStop();outStream->close();}
    }

    // Kotlin/TarsosDSP → ring buffer'a yazar
    void pushAudio(const float* src,int n,float inGain){
        // Minimal işlem - sadece ring'e yaz
        float tmp[kFrames*4];
        int cnt=(n<kFrames*4)?n:kFrames*4;
        float rms=0;
        for(int i=0;i<cnt;i++){
            tmp[i]=src[i]; 
            rms+=src[i]*src[i];
        }
        inLvl.store(sqrtf(rms/cnt));
        ring.push(tmp,cnt);
    }

    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream*,void* audioData,int32_t numFrames) override
    {
        auto* out=static_cast<float*>(audioData);

        if(!params.active.load(std::memory_order_acquire)){
            memset(out,0,numFrames*sizeof(float));
            return oboe::DataCallbackResult::Continue;
        }

        int avail=ring.avail();
        int toRead=(avail>=numFrames)?numFrames:avail;
        if(toRead>0) {
            ring.pop(procBuf,toRead);
        }
        // Buffer underrun - sessizlik
        if(toRead<numFrames) {
            memset(procBuf+toRead, 0, (numFrames-toRead)*sizeof(float));
        }

        // 🎵 OPTIMIZE EDİLMİŞ DSP ZİNCİRİ
        // Sadece aktif efektler işlenir
        
        // ⚡⚡⚡ NOISE GATE KALDIRILDI - KELİME KESİNTİSİNE NEDEN OLUYORDU ⚡⚡⚡
        // NoiseGate devre dışı - hiçbir ses kesilmeyecek

        float rob=params.robotize.load();
        if(rob>0.02f) vocoder.process(procBuf,numFrames,rob);

        float dist=params.distortion.load();
        if(dist>0.02f) tubeSat.process(procBuf,numFrames,dist);

        float bc=params.bitcrush.load();
        if(bc>0.02f) bitcrush.process(procBuf,numFrames,bc);

        float ch=params.chorus.load();
        if(ch>0.02f) chorus.process(procBuf,numFrames,ch);

        float ec=params.echoAmt.load();
        if(ec>0.02f) echo.process(procBuf,numFrames,ec);

        float rv=params.reverb.load();
        if(rv>0.02f) fdn.process(procBuf,numFrames,rv);

        // EQ - her zaman aktif (varsayılan 1.0)
        eq5.setGains(params.eqLow.load(),params.eqLowMid.load(),
                     params.eqMid.load(),params.eqHiMid.load(),params.eqHigh.load());
        eq5.process(procBuf,numFrames);

        // Son işlemler - her zaman
        limiter.process(procBuf,numFrames);

        float vol=params.outputGain.load();
        float rms=0;
        for(int i=0;i<numFrames;i++){
            float s=procBuf[i]*vol;
            s=(s>1.0f)?1.0f:(s<-1.0f)?-1.0f:s;
            out[i]=s; 
            rms+=s*s;
        }
        outLvl.store(sqrtf(rms/numFrames));
        return oboe::DataCallbackResult::Continue;
    }

    void onErrorAfterClose(oboe::AudioStream*,oboe::Result) {stop();start();}

    float getInLevel()  const{return inLvl.load();}
    float getOutLevel() const{return outLvl.load();}
};

// ============================================================
// JNI
// ============================================================
static std::unique_ptr<Engine> gEng;

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_mxw01_printpro_voicemorph_AudioEngineJNI_create(JNIEnv*,jobject){
    gEng=std::make_unique<Engine>();
    return gEng?JNI_TRUE:JNI_FALSE;
}
JNIEXPORT jboolean JNICALL
Java_com_mxw01_printpro_voicemorph_AudioEngineJNI_start(JNIEnv*,jobject){
    return(gEng&&gEng->start())?JNI_TRUE:JNI_FALSE;
}
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_AudioEngineJNI_stop(JNIEnv*,jobject){
    if(gEng)gEng->stop();
}
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_AudioEngineJNI_destroy(JNIEnv*,jobject){
    gEng.reset();
}
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_AudioEngineJNI_setActive(JNIEnv*,jobject,jboolean a){
    if(gEng)gEng->params.active.store(a,std::memory_order_release);
}
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_AudioEngineJNI_setParam(JNIEnv*env,jobject,jstring kj,jfloat v){
    if(!gEng)return;
    const char* k=env->GetStringUTFChars(kj,nullptr);
    if(!k)return;
    std::string key(k);
    env->ReleaseStringUTFChars(kj,k);
    auto& p=gEng->params;
    if     (key=="robotize")  p.robotize.store(v);
    else if(key=="distortion")p.distortion.store(v);
    else if(key=="reverb")    p.reverb.store(v);
    else if(key=="echo")      p.echoAmt.store(v);
    else if(key=="bitcrush")  p.bitcrush.store(v);
    else if(key=="chorus")    p.chorus.store(v);
    else if(key=="eqLow")     p.eqLow.store(v);
    else if(key=="eqLowMid")  p.eqLowMid.store(v);
    else if(key=="eqMid")     p.eqMid.store(v);
    else if(key=="eqHiMid")   p.eqHiMid.store(v);
    else if(key=="eqHigh")    p.eqHigh.store(v);
    else if(key=="volume")    p.outputGain.store(v);
    else if(key=="inputGain") p.inputGain.store(v);
    else if(key=="noiseGate") p.noiseGate.store(v);
}

// TarsosDSP → C++ audio push (pitch-shifted audio gelir buraya)
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_AudioEngineJNI_pushAudio(
    JNIEnv*env,jobject,jfloatArray arr,jint len,jfloat gain)
{
    if(!gEng)return;
    float* buf=env->GetFloatArrayElements(arr,nullptr);
    if(!buf)return;
    gEng->pushAudio(buf,len,gain);
    env->ReleaseFloatArrayElements(arr,buf,JNI_ABORT);
}

JNIEXPORT jfloat JNICALL
Java_com_mxw01_printpro_voicemorph_AudioEngineJNI_getInputLevel(JNIEnv*,jobject){
    return gEng?gEng->getInLevel():0.0f;
}
JNIEXPORT jfloat JNICALL
Java_com_mxw01_printpro_voicemorph_AudioEngineJNI_getOutputLevel(JNIEnv*,jobject){
    return gEng?gEng->getOutLevel():0.0f;
}

} // extern "C"
