import { registerPlugin } from '@capacitor/core';

export interface SoundPickerPlugin {
  pickSoundFile(): Promise<{ path: string; name: string }>;
  copySoundToAssets(options: { sourcePath: string; fileName: string }): Promise<{ success: boolean }>;
  getCurrentSoundPath(): Promise<{ path: string }>;
}

const SoundPicker = registerPlugin<SoundPickerPlugin>('SoundPicker', {
  web: () => import('./soundPicker.web').then(m => new m.SoundPickerWeb()),
});

export default SoundPicker;