// src/utils/BatteryOptimization.ts
import { Alert, Linking, NativeModules, Platform } from 'react-native';

/**
 * Android pil optimizasyonu yönetimi.
 * 
 * Android varsayılan olarak arka plan uygulamalarını pil tasarrufu için öldürür.
 * Bu izin alınırsa sistem uygulamayı "güvenilir" olarak işaretler ve öldürmez.
 */
export class BatteryOptimization {

  /**
   * Pil optimizasyonundan muaf olup olmadığımızı kontrol et
   */
  static async isIgnoringBatteryOptimizations(): Promise<boolean> {
    if (Platform.OS !== 'android') return true;

    try {
      // react-native-device-info veya custom native module gerekir
      const result = await NativeModules.PowerManagerModule?.isIgnoringBatteryOptimizations();
      return result === true;
    } catch {
      return false;
    }
  }

  /**
   * Kullanıcıdan pil optimizasyonunu devre dışı bırakmasını iste
   */
  static async requestDisableBatteryOptimization(): Promise<void> {
    if (Platform.OS !== 'android') return;

    const isIgnoring = await this.isIgnoringBatteryOptimizations();
    if (isIgnoring) {
      console.log('[Battery] Zaten pil optimizasyonundan muaf');
      return;
    }

    Alert.alert(
      'Yazıcı Servisi İzni',
      'Uygulamanın arka planda kesintisiz çalışması için pil optimizasyonunu kapatmanız gerekiyor.',
      [
        {
          text: 'Ayarlara Git',
          onPress: () => {
            // Doğrudan pil optimizasyonu sayfasına aç
            Linking.openURL('package:com.printerapp'); // kendi paket adını yaz
          },
        },
        {
          text: 'Sonra',
          style: 'cancel',
        },
      ]
    );
  }

  /**
   * İlk açılışta tüm gerekli izinleri toplu iste
   */
  static async requestAllPermissions(): Promise<void> {
    if (Platform.OS !== 'android') return;

    const { PermissionsAndroid } = await import('react-native');

    const permissions = [
      PermissionsAndroid.PERMISSIONS.BLUETOOTH_SCAN,
      PermissionsAndroid.PERMISSIONS.BLUETOOTH_CONNECT,
      PermissionsAndroid.PERMISSIONS.ACCESS_FINE_LOCATION,
    ];

    // Android 13+ bildirim izni
    if (Platform.Version >= 33) {
      permissions.push(PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS as any);
    }

    const results = await PermissionsAndroid.requestMultiple(permissions);

    const allGranted = Object.values(results).every(
      r => r === PermissionsAndroid.RESULTS.GRANTED
    );

    if (!allGranted) {
      console.warn('[Permissions] Bazı izinler reddedildi:', results);
    } else {
      console.log('[Permissions] Tüm izinler verildi');
    }

    // Pil optimizasyonu iznini ayrıca iste
    await this.requestDisableBatteryOptimization();
  }
}
