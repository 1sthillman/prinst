import { useState, useEffect, useCallback } from 'react';
import { ArrowLeft, Play, Square, Mic, Volume2, ChevronDown, ChevronUp } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { Capacitor } from '@capacitor/core';
import { cn } from '@/lib/utils';
import VoiceMorph from '@/plugins/voiceMorph';

interface Preset {
  id: string;
  name: string;
  category: string;
  description: string;
  accentHex: string;
}

const PRESETS: Preset[] = [
  { id: 'optimus_prime', name: 'Optimus Prime', category: 'Cinematic', description: 'Autobot commander', accentHex: '#C0392B' },
  { id: 'venom', name: 'Venom', category: 'Cinematic', description: 'We are Venom', accentHex: '#7D3C98' },
  { id: 'darth_vader', name: 'Darth Vader', category: 'Cinematic', description: 'Sith lord helmet', accentHex: '#E74C3C' },
  { id: 'thanos', name: 'Thanos', category: 'Cinematic', description: 'Mad Titan gravitas', accentHex: '#9B59B6' },
  { id: 'terminator', name: 'Terminator', category: 'Cinematic', description: 'T-800 CPU voice', accentHex: '#E74C3C' },
  { id: 'ghost_rider', name: 'Ghost Rider', category: 'Cinematic', description: 'Spirit of vengeance', accentHex: '#F39C12' },
  { id: 'smaug', name: 'Smaug', category: 'Cinematic', description: 'Chiefest of calamities', accentHex: '#E67E22' },
  { id: 'bane', name: 'Bane', category: 'Cinematic', description: 'CIA mask voice', accentHex: '#2C3E50' },
  { id: 'alien', name: 'Xenomorph', category: 'Creature', description: 'Perfect organism', accentHex: '#1ABC9C' },
  { id: 'predator', name: 'Predator', category: 'Creature', description: 'Yautja hunter', accentHex: '#2ECC71' },
  { id: 'demon', name: 'Demon Lord', category: 'Creature', description: 'Infernal entity', accentHex: '#C0392B' },
  { id: 'werewolf', name: 'Werewolf', category: 'Creature', description: 'Full moon howl', accentHex: '#D4AC0D' },
  { id: 'orc', name: 'Orc Warchief', category: 'Creature', description: 'For the Horde', accentHex: '#8B4513' },
  { id: 'robot', name: 'Android', category: 'Robot', description: 'Clean digital voice', accentHex: '#3498DB' },
  { id: 'cyborg', name: 'Cyborg', category: 'Robot', description: 'Human-machine hybrid', accentHex: '#00BCD4' },
  { id: 'glados', name: 'GLaDOS', category: 'Robot', description: 'Aperture Science AI', accentHex: '#F1C40F' },
  { id: 'hal9000', name: 'HAL 9000', category: 'Robot', description: "I'm sorry Dave", accentHex: '#FF0000' },
  { id: 'radio', name: 'Radio AM', category: 'Radio', description: 'AM static filter', accentHex: '#E67E22' },
  { id: 'walkie', name: 'Walkie Talkie', category: 'Radio', description: 'Field comms squelch', accentHex: '#27AE60' },
  { id: 'telephone', name: 'Telephone', category: 'Radio', description: '1970s handset', accentHex: '#D35400' },
  { id: 'underwater', name: 'Underwater', category: 'Environ', description: 'Deep ocean pressure', accentHex: '#2980B9' },
  { id: 'cave', name: 'Cave', category: 'Environ', description: 'Cavern echo chamber', accentHex: '#95A5A6' },
  { id: 'stadium', name: 'Stadium', category: 'Environ', description: '50k seat arena', accentHex: '#F39C12' },
  { id: 'chipmunk', name: 'Chipmunk', category: 'Cartoon', description: 'Alvin pitch up', accentHex: '#E74C3C' },
  { id: 'giant', name: 'Giant', category: 'Cartoon', description: 'Fee fi fo fum', accentHex: '#8E44AD' },
  { id: 'helium', name: 'Helium', category: 'Cartoon', description: 'Balloon gas', accentHex: '#1ABC9C' },
  { id: 'female', name: 'Voice Shift F', category: 'Shift', description: 'Feminine formant', accentHex: '#E91E8C' },
  { id: 'male', name: 'Voice Shift M', category: 'Shift', description: 'Masculine formant', accentHex: '#2196F3' },
  { id: 'whisper', name: 'Ghost Whisper', category: 'Shift', description: 'Ethereal phantom', accentHex: '#BDC3C7' },
  { id: 'evil_laugh', name: 'Evil Villain', category: 'Shift', description: 'Supervillain theatrics', accentHex: '#9B59B6' },
];

const CATEGORIES = ['All', 'Cinematic', 'Creature', 'Robot', 'Radio', 'Environ', 'Cartoon', 'Shift'];

export default function VoiceMorphPage() {
  const navigate = useNavigate();
  const [isActive, setIsActive] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [selectedEffect, setSelectedEffect] = useState<string | null>(null);
  const [selectedCategory, setSelectedCategory] = useState('All');
  const [inputLevel, setInputLevel] = useState(0);
  const [outputLevel, setOutputLevel] = useState(0);
  const [hasPermission, setHasPermission] = useState(false);
  const [showAdvanced, setShowAdvanced] = useState(false);

  // Advanced parameters
  const [volume, setVolume] = useState(0.85);
  const [inputGain, setInputGain] = useState(1.0);
  const [noiseGate, setNoiseGate] = useState(0.015);

  // Check if running on native platform
  const isNative = Capacitor.isNativePlatform();

  // Request permission on mount
  useEffect(() => {
    if (isNative) {
      VoiceMorph.requestPermission().then(result => {
        setHasPermission(result.granted);
        if (!result.granted) {
          toast.error('Mikrofon izni gerekli');
        }
      });
    }
  }, [isNative]);

  // Level monitoring
  useEffect(() => {
    if (!isActive) return;

    const interval = setInterval(async () => {
      const [inLevel, outLevel] = await Promise.all([
        VoiceMorph.getInputLevel(),
        VoiceMorph.getOutputLevel(),
      ]);
      setInputLevel(inLevel.level);
      setOutputLevel(outLevel.level);
    }, 100);

    return () => clearInterval(interval);
  }, [isActive]);

  const handleStart = useCallback(async () => {
    if (!isNative) {
      toast.error('Ses dönüştürme sadece Android\'de çalışır');
      return;
    }

    if (!hasPermission) {
      const result = await VoiceMorph.requestPermission();
      if (!result.granted) {
        toast.error('Mikrofon izni reddedildi');
        return;
      }
      setHasPermission(true);
    }

    setIsLoading(true);
    try {
      // Pass selected effect to startProcessing
      const result = await VoiceMorph.startProcessing({ 
        initialEffect: selectedEffect || undefined 
      });
      
      if (result.success) {
        setIsActive(true);
        
        if (selectedEffect) {
          const preset = PRESETS.find(p => p.id === selectedEffect);
          toast.success(`Başlatıldı: ${preset?.name || 'Voice Morph'}`);
        } else {
          toast.success('Ses dönüştürme başlatıldı');
        }
      } else {
        toast.error(result.message || 'Başlatma hatası');
      }
    } catch (error: any) {
      toast.error('Hata: ' + error.message);
    } finally {
      setIsLoading(false);
    }
  }, [isNative, hasPermission, selectedEffect]);

  const handleStop = useCallback(async () => {
    try {
      await VoiceMorph.stopProcessing();
      setIsActive(false);
      setInputLevel(0);
      setOutputLevel(0);
      toast.success('Ses dönüştürme durduruldu');
    } catch (error: any) {
      toast.error('Durdurma hatası: ' + error.message);
    }
  }, []);

  const handleSelectEffect = useCallback(async (effectId: string) => {
    setSelectedEffect(effectId);
    
    // Apply effect immediately if already active
    if (isActive) {
      try {
        await VoiceMorph.setEffect({ effectId });
        const preset = PRESETS.find(p => p.id === effectId);
        toast.success(`Efekt: ${preset?.name || effectId}`);
      } catch (error: any) {
        toast.error('Efekt değiştirme hatası');
      }
    } else {
      // Just select for later use when starting
      const preset = PRESETS.find(p => p.id === effectId);
      toast.info(`Seçildi: ${preset?.name || effectId}`);
    }
  }, [isActive]);

  const handleUpdateParam = useCallback(async (key: string, value: number) => {
    try {
      await VoiceMorph.updateParam({ key, value });
    } catch (error: any) {
      console.error('Parametre güncelleme hatası:', error);
    }
  }, []);

  const filteredPresets = selectedCategory === 'All' 
    ? PRESETS 
    : PRESETS.filter(p => p.category === selectedCategory);

  // Level bar component
  const LevelBar = ({ level, label, color }: { level: number; label: string; color: string }) => (
    <div className="space-y-1">
      <div className="flex items-center justify-between text-xs text-muted-foreground">
        <span>{label}</span>
        <span>{Math.round(level * 100)}%</span>
      </div>
      <div className="h-2 bg-muted rounded-full overflow-hidden">
        <div 
          className={cn("h-full transition-all duration-100", color)}
          style={{ width: `${level * 100}%` }}
        />
      </div>
    </div>
  );

  return (
    <div className="min-h-screen bg-background pb-20">
      {/* Header */}
      <div className="sticky top-0 z-40 bg-background/95 backdrop-blur-lg border-b">
        <div className="flex items-center gap-3 p-4">
          <button
            onClick={() => navigate(-1)}
            className="p-2 hover:bg-accent rounded-xl transition-colors"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <div className="flex items-center gap-2">
            <Mic className="w-6 h-6 text-purple-500" />
            <h1 className="text-xl font-bold">Voice Morph</h1>
          </div>
        </div>
      </div>

      <div className="p-4 space-y-4">
        {/* Control Button */}
        <button
          onClick={isActive ? handleStop : handleStart}
          disabled={isLoading || (!isNative && !isActive)}
          className={cn(
            "w-full py-4 rounded-2xl font-semibold flex items-center justify-center gap-2 transition-all",
            isActive
              ? "bg-red-500 hover:bg-red-600 text-white"
              : "bg-purple-500 hover:bg-purple-600 text-white disabled:opacity-50"
          )}
        >
          {isLoading ? (
            <>
              <div className="w-5 h-5 border-2 border-white/30 border-t-white rounded-full animate-spin" />
              Başlatılıyor...
            </>
          ) : isActive ? (
            <>
              <Square className="w-5 h-5" />
              Durdur
            </>
          ) : (
            <>
              <Play className="w-5 h-5" />
              Başlat
            </>
          )}
        </button>

        {/* Level Meters */}
        {isActive && (
          <div className="bg-card border rounded-2xl p-4 space-y-3 animate-fade-in-up">
            <LevelBar level={inputLevel} label="Giriş Seviyesi" color="bg-blue-500" />
            <LevelBar level={outputLevel} label="Çıkış Seviyesi" color="bg-green-500" />
          </div>
        )}

        {/* Category Filter */}
        <div className="bg-card border rounded-2xl p-4">
          <div className="flex gap-2 overflow-x-auto pb-2 scrollbar-hide">
            {CATEGORIES.map(cat => (
              <button
                key={cat}
                onClick={() => setSelectedCategory(cat)}
                className={cn(
                  "px-4 py-2 rounded-xl text-sm font-medium whitespace-nowrap transition-all",
                  selectedCategory === cat
                    ? "bg-purple-500 text-white"
                    : "bg-muted hover:bg-accent"
                )}
              >
                {cat}
              </button>
            ))}
          </div>
        </div>

        {/* Preset Grid */}
        <div className="space-y-3">
          <h2 className="text-lg font-semibold">Efektler</h2>
          <div className="grid grid-cols-2 gap-3">
            {filteredPresets.map((preset, index) => (
              <button
                key={preset.id}
                onClick={() => handleSelectEffect(preset.id)}
                disabled={!isNative}
                className={cn(
                  "p-4 rounded-2xl border text-left transition-all duration-200 animate-fade-in-up disabled:opacity-50",
                  selectedEffect === preset.id
                    ? "border-purple-500 bg-purple-500/10"
                    : "border-border bg-card hover:bg-accent hover:scale-105"
                )}
                style={{ 
                  animationDelay: `${index * 30}ms`,
                  borderLeftWidth: '4px',
                  borderLeftColor: selectedEffect === preset.id ? preset.accentHex : 'transparent'
                }}
              >
                <div className="flex items-start justify-between mb-2">
                  <h3 className="font-semibold text-sm">{preset.name}</h3>
                  {selectedEffect === preset.id && (
                    <div className="w-2 h-2 rounded-full bg-purple-500 animate-pulse" />
                  )}
                </div>
                <p className="text-xs text-muted-foreground line-clamp-2">
                  {preset.description}
                </p>
              </button>
            ))}
          </div>
        </div>

        {/* Advanced Settings */}
        <div className="bg-card border rounded-2xl overflow-hidden">
          <button
            onClick={() => setShowAdvanced(!showAdvanced)}
            className="w-full p-4 flex items-center justify-between hover:bg-accent/50 transition-colors"
          >
            <div className="flex items-center gap-2">
              <Volume2 className="w-4 h-4" />
              <span className="font-medium">Gelişmiş Ayarlar</span>
            </div>
            {showAdvanced ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
          </button>
          
          {showAdvanced && (
            <div className="border-t p-4 space-y-4 animate-fade-in-up">
              {/* Volume */}
              <div>
                <div className="flex items-center justify-between mb-2">
                  <label className="text-sm font-medium">Çıkış Seviyesi</label>
                  <span className="text-xs text-muted-foreground">{Math.round(volume * 100)}%</span>
                </div>
                <input
                  type="range"
                  min="0"
                  max="1"
                  step="0.01"
                  value={volume}
                  onChange={(e) => {
                    const val = parseFloat(e.target.value);
                    setVolume(val);
                    handleUpdateParam('volume', val);
                  }}
                  className="w-full"
                />
              </div>

              {/* Input Gain */}
              <div>
                <div className="flex items-center justify-between mb-2">
                  <label className="text-sm font-medium">Giriş Kazancı</label>
                  <span className="text-xs text-muted-foreground">{Math.round(inputGain * 100)}%</span>
                </div>
                <input
                  type="range"
                  min="0.5"
                  max="2"
                  step="0.1"
                  value={inputGain}
                  onChange={(e) => {
                    const val = parseFloat(e.target.value);
                    setInputGain(val);
                    handleUpdateParam('inputGain', val);
                  }}
                  className="w-full"
                />
              </div>

              {/* Noise Gate */}
              <div>
                <div className="flex items-center justify-between mb-2">
                  <label className="text-sm font-medium">Gürültü Eşiği</label>
                  <span className="text-xs text-muted-foreground">{(noiseGate * 1000).toFixed(1)}ms</span>
                </div>
                <input
                  type="range"
                  min="0.005"
                  max="0.050"
                  step="0.001"
                  value={noiseGate}
                  onChange={(e) => {
                    const val = parseFloat(e.target.value);
                    setNoiseGate(val);
                    handleUpdateParam('noiseGate', val);
                  }}
                  className="w-full"
                />
              </div>
            </div>
          )}
        </div>

        {/* Info */}
        {!isNative && (
          <div className="bg-yellow-500/10 border border-yellow-500/20 rounded-2xl p-4">
            <p className="text-sm text-yellow-600 dark:text-yellow-400">
              Ses dönüştürme özelliği sadece Android cihazlarda çalışır
            </p>
          </div>
        )}
      </div>
    </div>
  );
}
