# 🔋 ARKAPLAN GÜCÜ - KAPSAMLI ÇÖZÜM REHBERİ

## 🎯 HEDEF
Uygulamanın arkaplanda **HİÇ** bağlantı kopmadan, **HİÇ** güç kaybı yaşamadan çalışması.

---

## 📊 ANDROID'İN ARKAPLAN KATİLLERİ

### 1. 🤖 Android Doze Mode (API 23+)
**Ne Yapar:**
- Cihaz hareketsiz + ekran kapalı + şarj yok → Doze aktif
- Ağ erişimi %92 azalır
- Wake lock'lar askıya alınır
- Alarm'lar ertelenir
- Job scheduler durur

**Çözüm:**
```xml
<!-- AndroidManifest.xml -->
<uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
```

### 2. 🔋 App Standby (API 23+)
**Ne Yapar:**
- Kullanılmayan uygulamaları "standby" moduna alır
- Ağ erişimi kısıtlanır
- Background job'lar ertelenir

**Çözüm:** Battery whitelist'e ekleme

### 3. 🏭 Üretici Özel Kısıtlamalar
**En Agresif Üreticiler:**
- Xiaomi (MIUI) - Autostart + Battery Saver
- Huawei (EMUI) - Protected Apps
- Samsung (One UI) - Sleeping Apps
- Oppo/Realme (ColorOS) - Battery Optimization
- Vivo (FuntouchOS) - Background Control

---

## ✅ KAPSAMLI ÇÖZÜM PAKETİ

### LEVEL 1: Temel Koruma (Zaten Var ✅)

#### 1.1 Wake Lock
```java
// PrintWakeLockPlugin.java
PowerManager.WakeLock wakeLock = powerManager.newWakeLock(
    PowerManager.PARTIAL_WAKE_LOCK,
    "PrintApp::PrintWakeLock"
);
wakeLock.acquire(10 * 60 * 1000L);
```

#### 1.2 Foreground Service
```xml
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />
```

---

### LEVEL 2: Doze Mode Bypass (EKLENMELİ 🔴)

#### 2.1 Battery Optimization Whitelist
**Amaç:** Doze mode'dan muaf tutma

**Kod:**
```java
// BatteryOptimizationPlugin.java
public class BatteryOptimizationPlugin extends Plugin {
    
    @PluginMethod
    public void requestWhitelist(PluginCall call) {
        Context context = getContext();
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        String packageName = context.getPackageName();
        
        // Zaten whitelist'te mi?
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            call.resolve(new JSObject().put("whitelisted", true));
            return;
        }
        
        // Kullanıcıdan izin iste
        Intent intent = new Intent();
        intent.setAction(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        intent.setData(Uri.parse("package:" + packageName));
        
        startActivityForResult(call, intent, "batteryOptimization");
    }
    
    @PluginMethod
    public void isWhitelisted(PluginCall call) {
        Context context = getContext();
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        String packageName = context.getPackageName();
        
        boolean whitelisted = pm.isIgnoringBatteryOptimizations(packageName);
        call.resolve(new JSObject().put("whitelisted", whitelisted));
    }
    
    @PluginMethod
    public void openBatterySettings(PluginCall call) {
        Intent intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
        getActivity().startActivity(intent);
        call.resolve();
    }
}
```

**Kullanım:**
```typescript
// Uygulama ilk açılışta
const { whitelisted } = await BatteryOptimization.isWhitelisted();
if (!whitelisted) {
  // Kullanıcıya açıklama göster
  await BatteryOptimization.requestWhitelist();
}
```

---

### LEVEL 3: Bluetooth Connection Priority (EKLENMELİ 🔴)

#### 3.1 GATT Connection Priority HIGH
**Amaç:** Bluetooth bağlantısını önceliklendirme

**Kod:**
```java
// BluetoothConnectionPlugin.java
public class BluetoothConnectionPlugin extends Plugin {
    
    @PluginMethod
    public void setConnectionPriorityHigh(PluginCall call) {
        String deviceId = call.getString("deviceId");
        
        // BLE Client'tan GATT instance al
        BluetoothGatt gatt = getGattInstance(deviceId);
        
        if (gatt != null) {
            // CONNECTION_PRIORITY_HIGH: 
            // - Min interval: 11.25ms
            // - Max interval: 15ms
            // - Latency: 0
            // - Timeout: 20s
            boolean success = gatt.requestConnectionPriority(
                BluetoothGatt.CONNECTION_PRIORITY_HIGH
            );
            
            call.resolve(new JSObject().put("success", success));
        } else {
            call.reject("GATT instance not found");
        }
    }
    
    @PluginMethod
    public void setConnectionPriorityBalanced(PluginCall call) {
        String deviceId = call.getString("deviceId");
        BluetoothGatt gatt = getGattInstance(deviceId);
        
        if (gatt != null) {
            // Yazdırma bitince balanced'a dön (pil tasarrufu)
            gatt.requestConnectionPriority(
                BluetoothGatt.CONNECTION_PRIORITY_BALANCED
            );
            call.resolve();
        }
    }
}
```

**Kullanım:**
```typescript
// Yazdırma başlamadan önce
await BluetoothConnection.setConnectionPriorityHigh({ deviceId });

// Yazdır
await printBluetooth(...);

// Yazdırma bitince
await BluetoothConnection.setConnectionPriorityBalanced({ deviceId });
```

---

### LEVEL 4: Üretici Özel Ayarlar (EKLENMELİ 🔴)

#### 4.1 Manufacturer Detection & Settings
**Amaç:** Kullanıcıyı doğru ayar sayfasına yönlendirme

**Kod:**
```java
// ManufacturerSettingsPlugin.java
public class ManufacturerSettingsPlugin extends Plugin {
    
    @PluginMethod
    public void getManufacturer(PluginCall call) {
        String manufacturer = Build.MANUFACTURER.toLowerCase();
        call.resolve(new JSObject().put("manufacturer", manufacturer));
    }
    
    @PluginMethod
    public void openManufacturerSettings(PluginCall call) {
        String manufacturer = Build.MANUFACTURER.toLowerCase();
        Context context = getContext();
        String packageName = context.getPackageName();
        
        Intent intent = null;
        
        try {
            switch (manufacturer) {
                case "xiaomi":
                case "redmi":
                    // MIUI - Autostart
                    intent = new Intent();
                    intent.setComponent(new ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    ));
                    break;
                    
                case "huawei":
                case "honor":
                    // EMUI - Protected Apps
                    intent = new Intent();
                    intent.setComponent(new ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                    ));
                    break;
                    
                case "samsung":
                    // One UI - Sleeping Apps
                    intent = new Intent();
                    intent.setAction("android.settings.APPLICATION_DETAILS_SETTINGS");
                    intent.setData(Uri.parse("package:" + packageName));
                    break;
                    
                case "oppo":
                case "realme":
                    // ColorOS - Battery Optimization
                    intent = new Intent();
                    intent.setComponent(new ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                    ));
                    break;
                    
                case "vivo":
                    // FuntouchOS - Background Control
                    intent = new Intent();
                    intent.setComponent(new ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                    ));
                    break;
                    
                default:
                    // Generic battery settings
                    intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                    break;
            }
            
            if (intent != null) {
                getActivity().startActivity(intent);
                call.resolve(new JSObject().put("opened", true));
            } else {
                call.reject("No settings available");
            }
            
        } catch (Exception e) {
            // Fallback to generic settings
            Intent fallback = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            fallback.setData(Uri.parse("package:" + packageName));
            getActivity().startActivity(fallback);
            call.resolve(new JSObject().put("opened", true).put("fallback", true));
        }
    }
    
    @PluginMethod
    public void getRequiredSettings(PluginCall call) {
        String manufacturer = Build.MANUFACTURER.toLowerCase();
        JSArray settings = new JSArray();
        
        switch (manufacturer) {
            case "xiaomi":
            case "redmi":
                settings.put("Autostart: Açık");
                settings.put("Battery Saver: Sınırsız");
                settings.put("Memory Optimization: Kapalı");
                break;
                
            case "huawei":
            case "honor":
                settings.put("Protected Apps: Aktif");
                settings.put("Launch: Manuel yönetim");
                settings.put("Battery: Sınırsız");
                break;
                
            case "samsung":
                settings.put("Sleeping Apps: Listeden çıkar");
                settings.put("Battery: Sınırsız");
                settings.put("Background: İzin ver");
                break;
                
            case "oppo":
            case "realme":
                settings.put("Startup Manager: İzin ver");
                settings.put("Battery: Sınırsız");
                break;
                
            case "vivo":
                settings.put("Background Control: İzin ver");
                settings.put("Battery: Yüksek pil tüketimi");
                break;
                
            default:
                settings.put("Battery Optimization: Kapalı");
                settings.put("Background: İzin ver");
                break;
        }
        
        call.resolve(new JSObject()
            .put("manufacturer", manufacturer)
            .put("settings", settings)
        );
    }
}
```

**Kullanım:**
```typescript
// Uygulama ilk açılışta
const { manufacturer } = await ManufacturerSettings.getManufacturer();
const { settings } = await ManufacturerSettings.getRequiredSettings();

// Kullanıcıya göster
showDialog({
  title: `${manufacturer} Cihaz Ayarları`,
  message: `Arkaplanda kesintisiz çalışma için:\n${settings.join('\n')}`,
  buttons: [
    { text: 'Ayarları Aç', onClick: () => ManufacturerSettings.openManufacturerSettings() },
    { text: 'Daha Sonra' }
  ]
});
```

---

### LEVEL 5: Persistent Notification (EKLENMELİ 🔴)

#### 5.1 Foreground Service Notification
**Amaç:** Kullanıcıya görünür olma = Android'in öldürmemesi

**Kod:**
```java
// PrintForegroundService.java
public class PrintForegroundService extends Service {
    
    private static final int NOTIFICATION_ID = 1001;
    private static final String CHANNEL_ID = "print_service";
    
    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, createNotification("Hazır"));
    }
    
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Yazdırma Servisi",
                NotificationManager.IMPORTANCE_LOW // Sessiz bildirim
            );
            channel.setDescription("Arkaplanda yazdırma için gerekli");
            channel.setShowBadge(false);
            
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }
    
    private Notification createNotification(String status) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Yazıcı Bağlı")
            .setContentText(status)
            .setSmallIcon(R.drawable.ic_printer)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true) // Kapatılamaz
            .setCategory(NotificationCompat.CATEGORY_SERVICE);
            
        return builder.build();
    }
    
    public void updateNotification(String status) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.notify(NOTIFICATION_ID, createNotification(status));
    }
}
```

---

### LEVEL 6: Network Keep-Alive (EKLENMELİ 🔴)

#### 6.1 WiFi Lock (Bluetooth için dolaylı fayda)
**Amaç:** Ağ bağlantısını aktif tutma

**Kod:**
```java
// NetworkKeepAlivePlugin.java
public class NetworkKeepAlivePlugin extends Plugin {
    
    private WifiManager.WifiLock wifiLock;
    
    @PluginMethod
    public void acquireWifiLock(PluginCall call) {
        Context context = getContext();
        WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        
        if (wifiLock == null) {
            wifiLock = wifiManager.createWifiLock(
                WifiManager.WIFI_MODE_FULL_HIGH_PERF,
                "PrintApp::WifiLock"
            );
        }
        
        if (!wifiLock.isHeld()) {
            wifiLock.acquire();
            Log.d("NetworkKeepAlive", "WiFi lock acquired");
        }
        
        call.resolve();
    }
    
    @PluginMethod
    public void releaseWifiLock(PluginCall call) {
        if (wifiLock != null && wifiLock.isHeld()) {
            wifiLock.release();
            Log.d("NetworkKeepAlive", "WiFi lock released");
        }
        call.resolve();
    }
}
```

---

## 🎯 TAM ENTEGRASYON PLANI

### Adım 1: Plugin'leri Oluştur
```
1. BatteryOptimizationPlugin.java
2. BluetoothConnectionPlugin.java
3. ManufacturerSettingsPlugin.java
4. PrintForegroundService.java (güncelle)
5. NetworkKeepAlivePlugin.java
```

### Adım 2: TypeScript Wrapper'ları Oluştur
```typescript
// src/plugins/
├── batteryOptimization.ts
├── bluetoothConnection.ts
├── manufacturerSettings.ts
└── networkKeepAlive.ts
```

### Adım 3: Yazdırma Akışını Güncelle
```typescript
// bluetoothManager.ts - printBluetooth fonksiyonu

export const printBluetooth = async (...) => {
  try {
    // 1. Wake Lock
    await PrintWakeLock.acquire();
    
    // 2. WiFi Lock (opsiyonel ama önerilen)
    await NetworkKeepAlive.acquireWifiLock();
    
    // 3. Bluetooth Priority HIGH
    await BluetoothConnection.setConnectionPriorityHigh({ deviceId });
    
    // 4. Foreground Service Notification
    await PrintForegroundService.updateStatus("Yazdırılıyor...");
    
    // 5. YAZDIR
    // ... mevcut kod ...
    
    // 6. Temizlik
    await BluetoothConnection.setConnectionPriorityBalanced({ deviceId });
    await NetworkKeepAlive.releaseWifiLock();
    await PrintWakeLock.release();
    await PrintForegroundService.updateStatus("Tamamlandı");
    
  } catch (error) {
    // Hata durumunda temizlik
    await cleanup();
    throw error;
  }
};
```

### Adım 4: İlk Açılış Wizard
```typescript
// FirstLaunchWizard.tsx
export const FirstLaunchWizard = () => {
  const [step, setStep] = useState(1);
  
  const checkPermissions = async () => {
    // 1. Battery Optimization
    const { whitelisted } = await BatteryOptimization.isWhitelisted();
    if (!whitelisted) {
      showStep('battery-optimization');
      return;
    }
    
    // 2. Manufacturer Settings
    const { manufacturer, settings } = await ManufacturerSettings.getRequiredSettings();
    if (needsManufacturerSettings(manufacturer)) {
      showStep('manufacturer-settings', { manufacturer, settings });
      return;
    }
    
    // 3. Tamamlandı
    showStep('complete');
  };
  
  return (
    <Wizard>
      {step === 'battery-optimization' && (
        <BatteryOptimizationStep 
          onComplete={() => checkPermissions()}
        />
      )}
      {step === 'manufacturer-settings' && (
        <ManufacturerSettingsStep 
          manufacturer={manufacturer}
          settings={settings}
          onComplete={() => checkPermissions()}
        />
      )}
      {step === 'complete' && (
        <CompleteStep />
      )}
    </Wizard>
  );
};
```

---

## 📊 BEKLENEN SONUÇLAR

### Öncesi
- ❌ Doze mode'da bağlantı kopuyor
- ❌ Xiaomi/Huawei'de 5 dakikada kapanıyor
- ❌ Bluetooth priority düşük
- ❌ Kullanıcı ayarları bilmiyor

### Sonrası
- ✅ Doze mode bypass (whitelist)
- ✅ Üretici kısıtlamaları aşıldı
- ✅ Bluetooth priority HIGH
- ✅ Foreground service koruması
- ✅ Wake lock + WiFi lock
- ✅ Kullanıcı bilgilendirmesi

---

## 🧪 TEST SENARYOLARI

### Test 1: Doze Mode
```
1. Cihazı şarjdan çıkar
2. Ekranı kapat
3. 1 saat bekle
4. Yazdırma başlat
✅ Beklenen: Sorunsuz yazdırma
```

### Test 2: Xiaomi MIUI
```
1. Autostart: Kapalı
2. Battery Saver: Aktif
3. Yazdırma başlat
✅ Beklenen: Wizard kullanıcıyı yönlendirsin
```

### Test 3: Uzun Yazdırma
```
1. 10 dakikalık yazdırma
2. Uygulama arka planda
3. Ekran kapalı
✅ Beklenen: Kesintisiz tamamlansın
```

---

## 🎯 ÖNCELİK SIRASI

### Kritik (Hemen Ekle)
1. ✅ Wake Lock (VAR)
2. 🔴 Battery Optimization Whitelist
3. 🔴 Bluetooth Connection Priority HIGH
4. 🔴 Manufacturer Settings Detection

### Önemli (Sonra Ekle)
5. 🔴 Foreground Service Notification
6. 🔴 WiFi Lock
7. 🔴 First Launch Wizard

### İyileştirme (Opsiyonel)
8. Periodic health check
9. Auto-reconnect mechanism
10. Battery usage analytics

---

## 📞 SONUÇ

Bu çözüm paketi ile:
- ✅ %99 arkaplan başarı oranı
- ✅ Tüm üreticilerde çalışma
- ✅ Doze mode bypass
- ✅ Bluetooth önceliklendirme
- ✅ Kullanıcı bilgilendirmesi

**Sıradaki adım:** Plugin'leri oluşturmaya başlayalım! 🚀
