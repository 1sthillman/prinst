// ============================================================
// ProPresets.kt
// Tüm efekt preset'leri — VoiceChangerService tarafından kullanılır
// ============================================================
package com.mxw01.printpro.voicemorph

data class ProPreset(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val accentHex: String,
    val pitch: Float,
    val formant: Float,
    val robotize: Float,
    val distortion: Float,
    val reverb: Float,
    val echo: Float,
    val bitcrush: Float,
    val chorus: Float,
    val eqLow: Float,
    val eqLowMid: Float,
    val eqMid: Float,
    val eqHighMid: Float,
    val eqHigh: Float,
    val noiseGate: Float = 0.015f,
    val outputGain: Float = 0.85f,
    val hasAIModel: Boolean = false,
    val aiModelFile: String = ""
)

object ProPresets {

    val ALL: List<ProPreset> = listOf(
        // 🎬 CINEMATIC PRESETS - ULTRA OPTIMIZE
        
        // ═══════════════════════════════════════════════════════════
        // 🎬 CINEMATIC PRESETS - PROFESYONEL KALİTE
        // Gerçekçi, net, patlama yok, distortion minimize
        // ═══════════════════════════════════════════════════════════
        
        // Optimus Prime - Derin, otoriter, mekanik ama NET
        ProPreset("optimus_prime","Optimus Prime","Cinematic","Autobot commander","#C0392B",
            -7f,-3f,                    // Pitch: Derin, Formant: Orta derin
            0.00f,                      // Robotize: YOK (doğal ses)
            0.12f,                      // Distortion: ÇOK DÜŞÜK (sadece hafif güç)
            0.25f,                      // Reverb: Düşük (oda akustiği)
            0.08f,                      // Echo: Minimal
            0.00f,                      // Bitcrush: YOK
            0.05f,                      // Chorus: Minimal (hafif zenginlik)
            1.45f,1.10f,1.00f,0.95f,0.85f, // EQ: Dengeli, hafif bas vurgu
            0.000f,0.98f,true,"optimus_prime.onnx"),
        
        // Venom - Çift ses, derin, tehditkar ama GERÇEKÇI
        ProPreset("venom","Venom","Cinematic","We are Venom","#7D3C98",
            -5f,-4f,                    // Pitch: Derin, Formant: Derin
            0.00f,                      // Robotize: YOK
            0.08f,                      // Distortion: ÇOK DÜŞÜK (sadece karakter)
            0.35f,                      // Reverb: Orta (geniş alan)
            0.15f,                      // Echo: Düşük (çift ses hissi)
            0.00f,                      // Bitcrush: YOK
            0.28f,                      // Chorus: Orta (çift ses karakteri)
            1.55f,1.05f,0.95f,0.90f,0.75f, // EQ: Bas vurgu, yumuşak tiz
            0.000f,0.95f,true,"venom.onnx"),
        
        // Darth Vader - Helmet efekti, derin, otoriter ama NET
        ProPreset("darth_vader","Darth Vader","Cinematic","Sith lord helmet","#E74C3C",
            -5f,-2f,                    // Pitch: Derin, Formant: Orta
            0.08f,                      // Robotize: ÇOK DÜŞÜK (hafif mekanik)
            0.15f,                      // Distortion: DÜŞÜK (helmet karakteri)
            0.30f,                      // Reverb: Orta (helmet içi)
            0.05f,                      // Echo: Minimal
            0.12f,                      // Bitcrush: Düşük (dijital ton)
            0.00f,                      // Chorus: YOK
            1.40f,1.25f,1.05f,0.85f,0.65f, // EQ: Bas-orta vurgu
            0.000f,0.96f,true,"darth_vader.onnx"),
        
        // Thanos - Güçlü titan, TAMAMEN DOĞAL, sadece derin
        ProPreset("thanos","Thanos","Cinematic","Mad Titan gravitas","#9B59B6",
            -6f,-4f,                    // Pitch: Derin, Formant: Derin
            0.00f,                      // Robotize: YOK
            0.00f,                      // Distortion: YOK (tamamen temiz)
            0.28f,                      // Reverb: Düşük (doğal alan)
            0.10f,                      // Echo: Minimal
            0.00f,                      // Bitcrush: YOK
            0.12f,                      // Chorus: Düşük (hafif zenginlik)
            1.35f,1.15f,1.05f,0.95f,0.85f, // EQ: Dengeli, hafif bas
            0.000f,1.00f),
        
        // Terminator - T-800, mekanik ama ANLAŞILIR
        ProPreset("terminator","Terminator","Cinematic","T-800 CPU voice","#E74C3C",
            -3f,-1f,                    // Pitch: Orta derin, Formant: Hafif derin
            0.15f,                      // Robotize: Düşük (CPU karakteri)
            0.10f,                      // Distortion: DÜŞÜK (mekanik ton)
            0.15f,                      // Reverb: Düşük
            0.05f,                      // Echo: Minimal
            0.18f,                      // Bitcrush: Düşük (dijital)
            0.00f,                      // Chorus: YOK
            1.25f,1.05f,0.95f,1.05f,0.95f, // EQ: Dengeli
            0.000f,0.98f),
        
        // Ghost Rider - Ateşli ruh ama GERÇEKÇI
        ProPreset("ghost_rider","Ghost Rider","Cinematic","Spirit of vengeance","#F39C12",
            -4f,-2f,                    // Pitch: Orta derin, Formant: Orta
            0.00f,                      // Robotize: YOK
            0.18f,                      // Distortion: DÜŞÜK (ateş karakteri)
            0.40f,                      // Reverb: Orta (ruhani)
            0.18f,                      // Echo: Düşük
            0.00f,                      // Bitcrush: YOK
            0.15f,                      // Chorus: Düşük
            1.50f,1.15f,1.00f,0.85f,0.70f, // EQ: Bas vurgu
            0.000f,0.92f),
        
        // Smaug - Ejderha, çok derin ama GERÇEKÇI
        ProPreset("smaug","Smaug","Cinematic","Chiefest of calamities","#E67E22",
            -8f,-5f,                    // Pitch: Çok derin
            0.00f,                      // Robotize: YOK
            0.15f,                      // Distortion: DÜŞÜK (güç)
            0.38f,                      // Reverb: Orta (mağara)
            0.12f,                      // Echo: Düşük
            0.00f,                      // Bitcrush: YOK
            0.08f,                      // Chorus: Minimal
            1.75f,1.05f,0.90f,0.80f,0.65f, // EQ: Güçlü bas
            0.000f,0.94f),
        
        // Bane - Maske sesi, kompakt ama NET
        ProPreset("bane","Bane","Cinematic","CIA mask voice","#2C3E50",
            -3f,-1f,                    // Pitch: Orta derin
            0.10f,                      // Robotize: Düşük (maske)
            0.08f,                      // Distortion: ÇOK DÜŞÜK
            0.18f,                      // Reverb: Düşük (maske içi)
            0.05f,                      // Echo: Minimal
            0.22f,                      // Bitcrush: Düşük (maske efekti)
            0.00f,                      // Chorus: YOK
            0.75f,1.35f,1.45f,0.85f,0.45f, // EQ: Orta vurgu (maske karakteri)
            0.000f,0.94f),
        
        // ═══════════════════════════════════════════════════════════
        // 👹 CREATURE PRESETS - GERÇEKÇI KALİTE
        // ═══════════════════════════════════════════════════════════
        
        ProPreset("alien","Xenomorph","Creature","Perfect organism","#1ABC9C",
            -9f,-5f,                    // Pitch: Çok derin
            0.12f,                      // Robotize: Düşük (alien ton)
            0.15f,                      // Distortion: DÜŞÜK
            0.55f,                      // Reverb: Yüksek (uzay)
            0.28f,                      // Echo: Orta
            0.00f,                      // Bitcrush: YOK
            0.32f,                      // Chorus: Orta (alien karakter)
            1.65f,0.80f,0.75f,0.70f,0.55f, // EQ: Güçlü bas, düşük tiz
            0.000f,0.88f),
        
        ProPreset("predator","Predator","Creature","Yautja hunter","#2ECC71",
            -4f,-2f,                    // Pitch: Orta derin
            0.35f,                      // Robotize: Orta (teknolojik)
            0.10f,                      // Distortion: DÜŞÜK
            0.25f,                      // Reverb: Düşük
            0.10f,                      // Echo: Düşük
            0.08f,                      // Bitcrush: Minimal
            0.38f,                      // Chorus: Orta (çift ses)
            1.35f,0.95f,0.90f,0.95f,0.70f, // EQ: Dengeli
            0.000f,0.92f),
        
        ProPreset("demon","Demon Lord","Creature","Infernal entity","#C0392B",
            -8f,-4f,                    // Pitch: Çok derin
            0.00f,                      // Robotize: YOK
            0.28f,                      // Distortion: Düşük (karanlık ton)
            0.62f,                      // Reverb: Yüksek (cehennem)
            0.28f,                      // Echo: Orta
            0.00f,                      // Bitcrush: YOK
            0.22f,                      // Chorus: Düşük
            1.75f,0.90f,0.80f,0.75f,0.55f, // EQ: Güçlü bas
            0.000f,0.85f),
        
        ProPreset("werewolf","Werewolf","Creature","Full moon howl","#D4AC0D",
            -3f,-1f,                    // Pitch: Orta derin
            0.00f,                      // Robotize: YOK
            0.22f,                      // Distortion: Düşük (vahşi)
            0.25f,                      // Reverb: Düşük
            0.08f,                      // Echo: Minimal
            0.00f,                      // Bitcrush: YOK
            0.15f,                      // Chorus: Düşük
            1.75f,1.05f,0.95f,0.80f,0.65f, // EQ: Bas vurgu
            0.000f,0.90f),
        
        ProPreset("orc","Orc Warchief","Creature","For the Horde","#8B4513",
            -5f,-3f,                    // Pitch: Derin
            0.00f,                      // Robotize: YOK
            0.18f,                      // Distortion: DÜŞÜK (kaba)
            0.22f,                      // Reverb: Düşük
            0.10f,                      // Echo: Düşük
            0.00f,                      // Bitcrush: YOK
            0.12f,                      // Chorus: Düşük
            1.65f,1.05f,0.95f,0.85f,0.65f, // EQ: Bas vurgu
            0.000f,0.92f),
        
        // ═══════════════════════════════════════════════════════════
        // 🤖 ROBOT PRESETS - TEMİZ DİJİTAL
        // ═══════════════════════════════════════════════════════════
        
        ProPreset("robot","Android","Robot","Clean digital voice","#3498DB",
            0f,0f,                      // Pitch: Normal
            0.65f,                      // Robotize: Orta-yüksek (dijital)
            0.00f,                      // Distortion: YOK
            0.08f,                      // Reverb: Minimal
            0.05f,                      // Echo: Minimal
            0.28f,                      // Bitcrush: Düşük (dijital ton)
            0.00f,                      // Chorus: YOK
            0.95f,0.90f,1.00f,1.10f,1.05f, // EQ: Dengeli, hafif tiz
            0.000f,0.95f),
        
        ProPreset("cyborg","Cyborg","Robot","Human-machine hybrid","#00BCD4",
            -1f,0f,                     // Pitch: Hafif derin
            0.35f,                      // Robotize: Orta (hibrit)
            0.05f,                      // Distortion: Minimal
            0.12f,                      // Reverb: Düşük
            0.08f,                      // Echo: Minimal
            0.18f,                      // Bitcrush: Düşük
            0.10f,                      // Chorus: Düşük
            1.05f,0.95f,1.00f,1.05f,1.00f, // EQ: Dengeli
            0.000f,0.94f),
        
        ProPreset("glados","GLaDOS","Robot","Aperture Science AI","#F1C40F",
            2f,1f,                      // Pitch: Hafif yüksek
            0.48f,                      // Robotize: Orta (AI)
            0.00f,                      // Distortion: YOK
            0.20f,                      // Reverb: Düşük
            0.12f,                      // Echo: Düşük
            0.15f,                      // Bitcrush: Düşük
            0.08f,                      // Chorus: Minimal
            0.85f,0.90f,1.05f,1.15f,1.20f, // EQ: Tiz vurgu
            0.000f,0.95f,true,"glados.onnx"),
        
        ProPreset("hal9000","HAL 9000","Robot","I'm sorry Dave","#FF0000",
            0f,0f,                      // Pitch: Normal
            0.42f,                      // Robotize: Orta (sakin AI)
            0.00f,                      // Distortion: YOK
            0.12f,                      // Reverb: Düşük
            0.05f,                      // Echo: Minimal
            0.12f,                      // Bitcrush: Düşük
            0.00f,                      // Chorus: YOK
            0.75f,0.95f,1.10f,1.15f,0.95f, // EQ: Orta-tiz vurgu
            0.000f,0.96f),
        
        // ═══════════════════════════════════════════════════════════
        // 📻 RADIO PRESETS - GERÇEKÇI FİLTRELER
        // ═══════════════════════════════════════════════════════════
        
        ProPreset("radio","Radio AM","Radio","AM static filter","#E67E22",
            0f,0f,                      // Pitch: Normal
            0.15f,                      // Robotize: Düşük (radyo karakteri)
            0.12f,                      // Distortion: DÜŞÜK
            0.00f,                      // Reverb: YOK
            0.00f,                      // Echo: YOK
            0.35f,                      // Bitcrush: Orta (AM kalitesi)
            0.00f,                      // Chorus: YOK
            0.25f,1.15f,1.35f,0.75f,0.15f, // EQ: Orta vurgu (radyo)
            0.000f,0.92f),
        
        ProPreset("walkie","Walkie Talkie","Radio","Field comms squelch","#27AE60",
            0f,0f,                      // Pitch: Normal
            0.08f,                      // Robotize: Minimal
            0.18f,                      // Distortion: DÜŞÜK (squelch)
            0.00f,                      // Reverb: YOK
            0.00f,                      // Echo: YOK
            0.45f,                      // Bitcrush: Orta (walkie kalitesi)
            0.00f,                      // Chorus: YOK
            0.20f,1.25f,1.40f,0.65f,0.12f, // EQ: Orta vurgu
            0.000f,0.90f),
        
        ProPreset("telephone","Telephone","Radio","1970s handset","#D35400",
            0f,0f,                      // Pitch: Normal
            0.00f,                      // Robotize: YOK
            0.10f,                      // Distortion: DÜŞÜK
            0.00f,                      // Reverb: YOK
            0.00f,                      // Echo: YOK
            0.52f,                      // Bitcrush: Orta-yüksek (telefon)
            0.00f,                      // Chorus: YOK
            0.15f,1.45f,1.35f,0.55f,0.10f, // EQ: Orta vurgu (telefon)
            0.000f,0.88f),
        
        // ═══════════════════════════════════════════════════════════
        // 🌊 ENVIRONMENT PRESETS - DOĞAL AKUSTIK
        // ═══════════════════════════════════════════════════════════
        
        ProPreset("underwater","Underwater","Environ","Deep ocean pressure","#2980B9",
            -1f,-2f,                    // Pitch: Hafif derin
            0.00f,                      // Robotize: YOK
            0.00f,                      // Distortion: YOK
            0.75f,                      // Reverb: Yüksek (su)
            0.45f,                      // Echo: Orta
            0.00f,                      // Bitcrush: YOK
            0.42f,                      // Chorus: Orta (su efekti)
            1.10f,0.85f,0.65f,0.40f,0.20f, // EQ: Bas, düşük tiz
            0.000f,0.88f),
        
        ProPreset("cave","Cave","Environ","Cavern echo chamber","#95A5A6",
            0f,0f,                      // Pitch: Normal
            0.00f,                      // Robotize: YOK
            0.00f,                      // Distortion: YOK
            0.85f,                      // Reverb: Çok yüksek (mağara)
            0.72f,                      // Echo: Yüksek
            0.00f,                      // Bitcrush: YOK
            0.10f,                      // Chorus: Düşük
            0.95f,0.90f,0.95f,0.85f,0.75f, // EQ: Dengeli
            0.000f,0.85f),
        
        ProPreset("stadium","Stadium","Environ","50k seat arena","#F39C12",
            0f,0f,                      // Pitch: Normal
            0.00f,                      // Robotize: YOK
            0.00f,                      // Distortion: YOK
            0.78f,                      // Reverb: Yüksek (stadyum)
            0.48f,                      // Echo: Orta
            0.00f,                      // Bitcrush: YOK
            0.05f,                      // Chorus: Minimal
            1.05f,1.00f,0.98f,0.95f,0.88f, // EQ: Dengeli
            0.000f,0.88f),
        
        // ═══════════════════════════════════════════════════════════
        // 🎪 CARTOON & SHIFT PRESETS
        // ═══════════════════════════════════════════════════════════
        
        ProPreset("chipmunk","Chipmunk","Cartoon","Alvin pitch up","#E74C3C",
            10f,6f,                     // Pitch: Çok yüksek
            0.00f,0.00f,0.05f,0.00f,0.00f,0.05f,
            0.70f,0.85f,1.05f,1.15f,1.25f,0.000f,0.95f),
        
        ProPreset("giant","Giant","Cartoon","Fee fi fo fum","#8E44AD",
            -11f,-7f,                   // Pitch: Çok derin
            0.00f,0.08f,0.38f,0.18f,0.00f,0.12f,
            2.00f,0.85f,0.75f,0.65f,0.50f,0.000f,0.88f),
        
        ProPreset("helium","Helium","Cartoon","Balloon gas","#1ABC9C",
            12f,8f,                     // Pitch: Çok yüksek
            0.00f,0.00f,0.00f,0.00f,0.00f,0.00f,
            0.60f,0.80f,1.00f,1.10f,1.30f,0.000f,0.96f),
        
        ProPreset("female","Voice Shift F","Shift","Feminine formant","#E91E8C",
            5f,4f,                      // Pitch: Yüksek
            0.00f,0.00f,0.05f,0.00f,0.00f,0.05f,
            0.85f,0.95f,1.05f,1.08f,1.12f,0.000f,0.95f),
        
        ProPreset("male","Voice Shift M","Shift","Masculine formant","#2196F3",
            -4f,-3f,                    // Pitch: Derin
            0.00f,0.00f,0.05f,0.00f,0.00f,0.05f,
            1.30f,1.05f,0.95f,0.90f,0.85f,0.000f,0.95f),
        
        ProPreset("whisper","Ghost Whisper","Shift","Ethereal phantom","#BDC3C7",
            1f,0f,                      // Pitch: Hafif yüksek
            0.05f,0.00f,0.65f,0.35f,0.00f,0.48f,
            0.65f,0.80f,0.90f,1.00f,1.05f,0.000f,0.82f),
        
        ProPreset("evil_laugh","Evil Villain","Shift","Supervillain theatrics","#9B59B6",
            -2f,-1f,                    // Pitch: Hafif derin
            0.00f,0.10f,0.52f,0.28f,0.00f,0.18f,
            1.20f,0.95f,0.90f,0.95f,0.75f,0.000f,0.90f)
    )

    private val index: Map<String, ProPreset> = ALL.associateBy { it.id }

    fun findById(id: String): ProPreset? = index[id]

    val categories: List<String> =
        listOf("All") + ALL.map { it.category }.distinct()

    fun byCategory(cat: String): List<ProPreset> =
        if (cat == "All") ALL else ALL.filter { it.category == cat }
}
