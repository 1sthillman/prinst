// App.tsx
import React, { useEffect, useRef, useState } from 'react';
import {
  View,
  Text,
  StyleSheet,
  StatusBar,
  Platform,
} from 'react-native';
import { PrinterService } from './src/services/PrinterService';
import { BatteryOptimization } from './src/utils/BatteryOptimization';
import { ServiceStatus } from './src/types/printer.types';

export default function App() {
  const [status, setStatus] = useState<ServiceStatus>({
    running: false,
    firebaseConnected: false,
    printerConnected: false,
    queueLength: 0,
  });
  const serviceRef = useRef<PrinterService | null>(null);
  const statusInterval = useRef<ReturnType<typeof setInterval> | null>(null);

  useEffect(() => {
    initializeService();
    return () => {
      if (statusInterval.current) clearInterval(statusInterval.current);
      // NOT: Servisi burada durdurma! Uygulama kapansa da servis yaşamalı.
    };
  }, []);

  const initializeService = async () => {
    try {
      // 1. Gerekli izinleri al (pil optimizasyonu dahil)
      await BatteryOptimization.requestAllPermissions();

      // 2. Servisi başlat (singleton, sadece bir kez başlar)
      serviceRef.current = PrinterService.getInstance();
      await serviceRef.current.start();

      // 3. UI'ı düzenli güncelle
      statusInterval.current = setInterval(() => {
        if (serviceRef.current) {
          setStatus(serviceRef.current.getStatus());
        }
      }, 2000);

    } catch (error) {
      console.error('[App] Servis başlatma hatası:', error);
    }
  };

  return (
    <View style={styles.container}>
      <StatusBar barStyle="light-content" backgroundColor="#1a1a2e" />

      <Text style={styles.title}>🖨️ Yazıcı Servisi</Text>

      <View style={styles.card}>
        <StatusRow
          label="Servis"
          active={status.running}
          activeText="Çalışıyor"
          inactiveText="Durdu"
        />
        <StatusRow
          label="Firebase"
          active={status.firebaseConnected}
          activeText="Bağlı"
          inactiveText="Bağlanıyor..."
        />
        <StatusRow
          label="Yazıcı"
          active={status.printerConnected}
          activeText="Bağlı"
          inactiveText="Aranıyor..."
        />
        <View style={styles.row}>
          <Text style={styles.label}>Kuyruk</Text>
          <Text style={styles.value}>{status.queueLength} iş</Text>
        </View>
      </View>

      <Text style={styles.note}>
        Uygulama kapatılsa da servis arka planda çalışmaya devam eder.
      </Text>
    </View>
  );
}

function StatusRow({
  label,
  active,
  activeText,
  inactiveText,
}: {
  label: string;
  active: boolean;
  activeText: string;
  inactiveText: string;
}) {
  return (
    <View style={styles.row}>
      <Text style={styles.label}>{label}</Text>
      <View style={[styles.badge, active ? styles.badgeActive : styles.badgeInactive]}>
        <Text style={styles.badgeText}>
          {active ? `✓ ${activeText}` : `⏳ ${inactiveText}`}
        </Text>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: '#1a1a2e',
    alignItems: 'center',
    justifyContent: 'center',
    padding: 24,
  },
  title: {
    fontSize: 24,
    fontWeight: 'bold',
    color: '#e0e0e0',
    marginBottom: 32,
  },
  card: {
    backgroundColor: '#16213e',
    borderRadius: 16,
    padding: 20,
    width: '100%',
    gap: 16,
    borderWidth: 1,
    borderColor: '#0f3460',
  },
  row: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  label: {
    color: '#a0a0b0',
    fontSize: 15,
    fontWeight: '500',
  },
  value: {
    color: '#e0e0e0',
    fontSize: 15,
    fontWeight: '600',
  },
  badge: {
    paddingHorizontal: 12,
    paddingVertical: 4,
    borderRadius: 20,
  },
  badgeActive: {
    backgroundColor: '#0d4f2e',
  },
  badgeInactive: {
    backgroundColor: '#3d2b0d',
  },
  badgeText: {
    color: '#e0e0e0',
    fontSize: 13,
    fontWeight: '600',
  },
  note: {
    marginTop: 24,
    color: '#666680',
    fontSize: 13,
    textAlign: 'center',
    lineHeight: 20,
  },
});
