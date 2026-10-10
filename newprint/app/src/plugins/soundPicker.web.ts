import { WebPlugin } from '@capacitor/core';
import type { SoundPickerPlugin } from './soundPicker';

export class SoundPickerWeb extends WebPlugin implements SoundPickerPlugin {
  async pickSoundFile(): Promise<{ path: string; name: string }> {
    return new Promise((resolve, reject) => {
      const input = document.createElement('input');
      input.type = 'file';
      input.accept = 'audio/*';
      
      input.onchange = (event) => {
        const file = (event.target as HTMLInputElement).files?.[0];
        if (file) {
          const url = URL.createObjectURL(file);
          resolve({
            path: url,
            name: file.name
          });
        } else {
          reject(new Error('No file selected'));
        }
      };
      
      input.click();
    });
  }

  async copySoundToAssets(): Promise<{ success: boolean }> {
    // Web'de assets'e kopyalama yapılamaz, sadece URL kullanılır
    return { success: true };
  }

  async getCurrentSoundPath(): Promise<{ path: string }> {
    return { path: 'assets/donation_sound.mp3' };
  }
}