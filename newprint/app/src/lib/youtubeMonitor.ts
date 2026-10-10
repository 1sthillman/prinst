// ============================================
// YouTube Live Monitor - Capacitor Plugin Interface
// ============================================

import { registerPlugin } from '@capacitor/core';

export interface YouTubeMonitorPlugin {
  startMonitoring(options: { url: string }): Promise<{ success: boolean; message: string }>;
  stopMonitoring(): Promise<{ success: boolean; message: string }>;
  addListener(
    eventName: 'youtubeStatus',
    listenerFunc: (data: { status: string }) => void
  ): Promise<any>;
  addListener(
    eventName: 'youtubeSuperChat',
    listenerFunc: (data: {
      authorName: string;
      amountTL: number;
      amountDisplay: string;
      message: string;
      totalToday: number;
      countToday: number;
      newBalance: number;
    }) => void
  ): Promise<any>;
  addListener(
    eventName: 'youtubeNormalChat',
    listenerFunc: (data: {
      id: string;
      authorName: string;
      authorChannelId?: string;
      message: string;
      avatarUrl?: string;
      timestamp: string;
    }) => void
  ): Promise<any>;
  addListener(
    eventName: 'youtubeError',
    listenerFunc: (data: { error: string }) => void
  ): Promise<any>;
  removeAllListeners(): Promise<void>;
}

const YouTubeMonitor = registerPlugin<YouTubeMonitorPlugin>('YouTubeMonitor', {
  web: () => import('./youtubeMonitorWeb').then(m => new m.YouTubeMonitorWeb()),
});

export default YouTubeMonitor;
