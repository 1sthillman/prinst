import { WebPlugin } from '@capacitor/core';
import type { VoiceMorphPlugin } from './voiceMorph';

export class VoiceMorphWeb extends WebPlugin implements VoiceMorphPlugin {
  async startProcessing(): Promise<{ success: boolean; message?: string }> {
    console.log('VoiceMorph not available on web');
    return { success: false, message: 'Voice morphing is only available on Android' };
  }

  async stopProcessing(): Promise<{ success: boolean }> {
    return { success: false };
  }

  async setEffect(options: { effectId: string }): Promise<{ success: boolean }> {
    console.log('setEffect called with:', options);
    return { success: false };
  }

  async updateParam(options: { key: string; value: number }): Promise<{ success: boolean }> {
    console.log('updateParam called with:', options);
    return { success: false };
  }

  async getInputLevel(): Promise<{ level: number }> {
    return { level: 0 };
  }

  async getOutputLevel(): Promise<{ level: number }> {
    return { level: 0 };
  }

  async requestPermission(): Promise<{ granted: boolean }> {
    return { granted: false };
  }
}
