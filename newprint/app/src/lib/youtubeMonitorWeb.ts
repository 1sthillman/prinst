// ============================================
// YouTube Monitor - Web Fallback (Mock)
// ============================================

import { WebPlugin } from '@capacitor/core';
import type { YouTubeMonitorPlugin } from './youtubeMonitor';

export class YouTubeMonitorWeb extends WebPlugin implements YouTubeMonitorPlugin {
  async startMonitoring(options: { url: string }): Promise<{ success: boolean; message: string }> {
    console.log('YouTube Monitor (Web): startMonitoring', options);
    return { success: false, message: 'YouTube Monitor sadece Android\'de çalışır' };
  }

  async stopMonitoring(): Promise<{ success: boolean; message: string }> {
    console.log('YouTube Monitor (Web): stopMonitoring');
    return { success: false, message: 'YouTube Monitor sadece Android\'de çalışır' };
  }
}
