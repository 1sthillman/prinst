import { registerPlugin } from '@capacitor/core';

export interface VoiceMorphPreset {
  id: string;
  name: string;
  category: string;
  description: string;
  accentHex: string;
  pitch: number;
  formant: number;
  robotize: number;
  distortion: number;
  reverb: number;
  echo: number;
  bitcrush: number;
  chorus: number;
  eqLow: number;
  eqLowMid: number;
  eqMid: number;
  eqHighMid: number;
  eqHigh: number;
  noiseGate: number;
  outputGain: number;
  hasAIModel: boolean;
  aiModelFile: string;
}

export interface VoiceMorphPlugin {
  /**
   * Ses işlemeyi başlat
   */
  startProcessing(options?: { initialEffect?: string }): Promise<{ success: boolean; message?: string }>;
  
  /**
   * Ses işlemeyi durdur
   */
  stopProcessing(): Promise<{ success: boolean }>;
  
  /**
   * Efekt preset'i uygula
   */
  setEffect(options: { effectId: string }): Promise<{ success: boolean }>;
  
  /**
   * Parametre güncelle
   */
  updateParam(options: { key: string; value: number }): Promise<{ success: boolean }>;
  
  /**
   * Input seviyesini al
   */
  getInputLevel(): Promise<{ level: number }>;
  
  /**
   * Output seviyesini al
   */
  getOutputLevel(): Promise<{ level: number }>;
  
  /**
   * Mikrofon izni iste
   */
  requestPermission(): Promise<{ granted: boolean }>;
}

const VoiceMorph = registerPlugin<VoiceMorphPlugin>('VoiceMorph', {
  web: () => import('./voiceMorph.web').then(m => new m.VoiceMorphWeb()),
});

export default VoiceMorph;
