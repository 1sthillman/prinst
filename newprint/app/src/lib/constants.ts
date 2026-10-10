// ============================================
// MXW01 Print Pro - Sabitler
// ============================================

import type { 
  PrinterSettings, 
  AppSettings, 
  STSettings, 
  BarcodeFormat, 
  DitherType, 
  SeparatorStyle, 
  BoxStyle, 
  AlignType, 
  BannerDirection,
  NavItem,
  ImageEffects
} from '@/types';

// Bluetooth UUID'leri
export const SERVICE_UUID = '0000ae30-0000-1000-8000-00805f9b34fb';
export const CMD_CHAR_UUID = '0000ae01-0000-1000-8000-00805f9b34fb';
export const DATA_CHAR_UUID = '0000ae03-0000-1000-8000-00805f9b34fb';

// Yazıcı komutları
export const COMMANDS = {
  RESET: '2221A70000000000',
  PREPARE: '2221B10001000000FF',
  INIT: '2221A10001000000FF',
  END_PRINT: '2221AD000100000000',
  FEED: '2221A40001000000',
  CUT: '2221A30001000000',
  BEEP: '2221B500020000000100',
};

// Yoğunluk değerleri
export const INTENSITY = {
  LIGHT: 0x30,   // 48 - Çok açık
  NORMAL: 0x5D,  // 93 - Normal (varsayılan)
  DARK: 0xA0,    // 160 - Çok koyu
};

// Kağıt boyutları
export const PAPER_WIDTH = {
  MM58: 58,
  MM80: 80,
} as const;

// Piksel genişlikleri
export const PIXEL_WIDTH: Record<number, number> = {
  [PAPER_WIDTH.MM58]: 384,
  [PAPER_WIDTH.MM80]: 576,
};

// Satır başına byte
export const BYTES_PER_ROW: Record<number, number> = {
  [PAPER_WIDTH.MM58]: 48,
  [PAPER_WIDTH.MM80]: 72,
};

// Varsayılan yazıcı ayarları
export const DEFAULT_PRINTER_SETTINGS: PrinterSettings = {
  paperWidth: PAPER_WIDTH.MM58,
  intensity: INTENSITY.NORMAL,
  rowDelayMs: 15,
  printJobByJob: false,
  autoFeed: true,
  feedLines: 3,
  cutPaper: false,
  soundEnabled: true,
  vibrationEnabled: true,
  // Chunk-based printing ayarları - ARKA PLAN OPTİMİZE
  chunkSize: 50,        // Her chunk'ta 50 satır (arka plan için optimize - daha az chunk)
  chunkDelayMs: 0,      // Chunk arası SIFIR bekleme (Android throttle'ı yüzünden)
};

// Varsayılan uygulama ayarları
export const DEFAULT_APP_SETTINGS: AppSettings = {
  theme: 'dark',
  language: 'tr',
  defaultFontSize: 24,
  defaultPaperWidth: 58,
  autoSave: true,
  showGrid: false,
  gridSize: 10,
  snapToGrid: false,
  defaultDither: 'steinberg',
  previewQuality: 'high',
};

// Varsayılan ST ayarları
export const DEFAULT_ST_SETTINGS: STSettings = {
  enabled: false,
  firebaseConfig: {
    apiKey: '',
    authDomain: '',
    projectId: '',
    storageBucket: '',
    messagingSenderId: '',
    appId: '',
  },
  collectionPath: 'print_queue',
  documentIdField: 'id',
  imageField: 'image',
  autoPrint: true,
  printDelay: 1000,
  deleteAfterPrint: false,
  maxQueueSize: 50,
  
  // ✅ Görsel yazdırma ayarları
  imagePrintSettings: {
    rowDelayMs: 0,              // Varsayılan: Gecikme yok (hızlı)
    chunkDelayMs: 0,            // Varsayılan: SIFIR chunk gecikmesi (arka plan optimize)
    density: 70,                // Varsayılan: %70 yoğunluk (112/160 intensity)
    threshold: 128,             // Varsayılan: Orta eşik (0-255)
    ditherAlgorithm: 'floyd-steinberg',  // Varsayılan: En iyi kalite
  },
};

// Font boyutları
export const FONT_SIZES = [8, 10, 12, 14, 16, 18, 20, 24, 28, 32, 36, 40, 48, 56, 64, 72, 96, 120, 160];

// QR kod boyutları
export const QR_SIZES = [120, 150, 180, 200, 250, 300, 350, 400];

// Barkod yükseklikleri
export const BARCODE_HEIGHTS = [40, 50, 60, 80, 100, 120];

// Barkod formatları
export const BARCODE_FORMATS: { value: BarcodeFormat; label: string }[] = [
  { value: 'code128', label: 'Code 128' },
  { value: 'ean13', label: 'EAN-13' },
  { value: 'ean8', label: 'EAN-8' },
  { value: 'upc', label: 'UPC' },
  { value: 'itf14', label: 'ITF-14' },
  { value: 'code39', label: 'Code 39' },
];

// Dithering algoritmaları
export const DITHER_OPTIONS: { value: DitherType; label: string }[] = [
  { value: 'steinberg', label: 'Steinberg (Önerilen)' },
  { value: 'atkinson', label: 'Atkinson' },
  { value: 'floyd', label: 'Floyd-Steinberg' },
  { value: 'none', label: 'Yok' },
];

// Post-it renkleri
export const POSTIT_COLORS = [
  { value: 'yellow', label: 'Sarı', bg: '#fef3c7', border: '#f59e0b' },
  { value: 'pink', label: 'Pembe', bg: '#fce7f3', border: '#ec4899' },
  { value: 'blue', label: 'Mavi', bg: '#dbeafe', border: '#3b82f6' },
  { value: 'green', label: 'Yeşil', bg: '#d1fae5', border: '#10b981' },
  { value: 'orange', label: 'Turuncu', bg: '#ffedd5', border: '#f97316' },
];

// Ayırıcı stilleri
export const SEPARATOR_STYLES: { value: SeparatorStyle; label: string }[] = [
  { value: 'solid', label: 'Düz Çizgi' },
  { value: 'dashed', label: 'Kesik Çizgi' },
  { value: 'dotted', label: 'Noktalı' },
  { value: 'double', label: 'Çift Çizgi' },
  { value: 'thick', label: 'Kalın Çizgi' },
];

// Kutu stilleri
export const BOX_STYLES: { value: BoxStyle; label: string }[] = [
  { value: 'single', label: 'Tek Çizgi' },
  { value: 'double', label: 'Çift Çizgi' },
  { value: 'rounded', label: 'Yuvarlak Köşe' },
];

// Hizalama seçenekleri
export const ALIGN_OPTIONS: { value: AlignType; label: string; icon: string }[] = [
  { value: 'left', label: 'Sola', icon: 'AlignLeft' },
  { value: 'center', label: 'Ortala', icon: 'AlignCenter' },
  { value: 'right', label: 'Sağa', icon: 'AlignRight' },
];

// Banner yönleri
export const BANNER_DIRECTIONS: { value: BannerDirection; label: string }[] = [
  { value: 'ttb', label: 'Yukarıdan Aşağıya' },
  { value: 'btt', label: 'Aşağıdan Yukarıya' },
];

// Döndürme açıları
export const ROTATE_ANGLES = [0, 90, 180, 270];

// Yakınlaştırma seviyeleri
export const ZOOM_LEVELS = [25, 50, 75, 100, 125, 150, 200, 300, 400];

// Grid boyutları
export const GRID_SIZES = [5, 10, 20, 50];

// Maksimum canvas boyutu
export const MAX_CANVAS_HEIGHT = 10000;

// Minimum canvas boyutu
export const MIN_CANVAS_HEIGHT = 200;

// Varsayılan satır yüksekliği
export const DEFAULT_LINE_HEIGHT = 16;

// Maksimum kuyruk boyutu
export const MAX_QUEUE_SIZE = 100;

// Otomatik kaydetme aralığı (ms)
export const AUTO_SAVE_INTERVAL = 30000;

// Toast bildirim süresi (ms)
export const TOAST_DURATION = 3000;

// Bluetooth tarama süresi (ms)
export const BLUETOOTH_SCAN_DURATION = 10000;

// Bağlantı zaman aşımı (ms)
export const CONNECTION_TIMEOUT = 30000;

// Yazdırma zaman aşımı (ms)
export const PRINT_TIMEOUT = 60000;

// Yeniden deneme sayısı
export const MAX_RETRY_COUNT = 3;

// Yeniden deneme gecikmesi (ms)
export const RETRY_DELAY = 1000;

// Local storage anahtarları
export const STORAGE_KEYS = {
  PRINTER_SETTINGS: 'mxw01_printer_settings',
  APP_SETTINGS: 'mxw01_app_settings',
  ST_SETTINGS: 'mxw01_st_settings',
  JOBS: 'mxw01_jobs',
  TEMPLATES: 'mxw01_templates',
  HISTORY: 'mxw01_history',
  CLIPBOARD: 'mxw01_clipboard',
  LAST_DEVICE: 'mxw01_last_device',
  THEME: 'mxw01_theme',
};

// Şablon kategorileri (templates.ts'den import edilecek)
export { TEMPLATE_CATEGORIES } from './templates';

// Hazır şablonlar (templates.ts'den import edilecek)
export { DEFAULT_TEMPLATES } from './templates';

// İzinler
export const PERMISSIONS = {
  BLUETOOTH: 'bluetooth',
  LOCATION: 'location',
  STORAGE: 'storage',
  CAMERA: 'camera',
};

// Navigasyon öğeleri
export const NAV_ITEMS: NavItem[] = [
  { id: 'home', label: 'Ana Sayfa', icon: 'Home', path: '/' },
  { id: 'add', label: 'Ekle', icon: 'PlusCircle', path: '/add' },
  { id: 'templates', label: 'Şablonlar', icon: 'LayoutTemplate', path: '/templates' },
  { id: 'st', label: 'ST', icon: 'Zap', path: '/st' },
  { id: 'settings', label: 'Ayarlar', icon: 'Settings', path: '/settings' },
];

// Ekleme menüsü öğeleri
export const ADD_MENU_ITEMS = [
  { id: 'text', label: 'Metin', icon: 'Type', color: 'bg-blue-500' },
  { id: 'image', label: 'Görsel', icon: 'Image', color: 'bg-green-500' },
  { id: 'qr', label: 'QR Kod', icon: 'QrCode', color: 'bg-purple-500' },
  { id: 'barcode', label: 'Barkod', icon: 'Barcode', color: 'bg-orange-500' },
  { id: 'table', label: 'Tablo', icon: 'Table', color: 'bg-pink-500' },
  { id: 'banner', label: 'Pankart', icon: 'Scroll', color: 'bg-red-500' },
  { id: 'box', label: 'Kutu', icon: 'Square', color: 'bg-yellow-500' },
  { id: 'separator', label: 'Ayırıcı', icon: 'Minus', color: 'bg-gray-500' },
  { id: 'feed', label: 'Boşluk', icon: 'Space', color: 'bg-slate-500' },
];

// Görsel efekt varsayılanları
export const DEFAULT_IMAGE_EFFECTS: ImageEffects = {
  brightness: 100,
  contrast: 100,
  saturation: 100,
  gamma: 100,
  sharpness: 0,
  blur: 0,
  threshold: 128,
  invert: false,
  grayscale: false,
  sepia: false,
  hueRotate: 0,
};

// Efekt aralıkları
export const EFFECT_RANGES = {
  brightness: { min: 0, max: 200, step: 1 },
  contrast: { min: 0, max: 200, step: 1 },
  saturation: { min: 0, max: 200, step: 1 },
  gamma: { min: 50, max: 200, step: 1 },
  sharpness: { min: 0, max: 100, step: 1 },
  blur: { min: 0, max: 20, step: 0.5 },
  threshold: { min: 0, max: 255, step: 1 },
  hueRotate: { min: 0, max: 360, step: 1 },
};

// Boyut birimleri
export const SIZE_UNITS = ['px', 'mm', 'cm', 'in'];

// Zaman formatları
export const TIME_FORMATS = [
  'HH:mm',
  'HH:mm:ss',
  'h:mm A',
  'h:mm:ss A',
];

// Tarih formatları
export const DATE_FORMATS = [
  'DD/MM/YYYY',
  'MM/DD/YYYY',
  'YYYY-MM-DD',
  'DD.MM.YYYY',
];

// Dil seçenekleri
export const LANGUAGES = [
  { value: 'tr', label: 'Türkçe' },
  { value: 'en', label: 'English' },
];

// Tema seçenekleri
export const THEMES = [
  { value: 'dark', label: 'Koyu' },
  { value: 'light', label: 'Açık' },
  { value: 'auto', label: 'Otomatik' },
];

// Hata mesajları
export const ERROR_MESSAGES = {
  BLUETOOTH_NOT_SUPPORTED: 'Bluetooth desteklenmiyor',
  BLUETOOTH_DISABLED: 'Bluetooth kapalı',
  DEVICE_NOT_FOUND: 'Cihaz bulunamadı',
  CONNECTION_FAILED: 'Bağlantı başarısız',
  CONNECTION_LOST: 'Bağlantı kesildi',
  PRINT_FAILED: 'Yazdırma başarısız',
  INVALID_IMAGE: 'Geçersiz görsel',
  INVALID_DATA: 'Geçersiz veri',
  QUEUE_FULL: 'Kuyruk dolu',
  STORAGE_ERROR: 'Depolama hatası',
  PERMISSION_DENIED: 'İzin reddedildi',
  NETWORK_ERROR: 'Ağ hatası',
  TIMEOUT: 'Zaman aşımı',
  UNKNOWN: 'Bilinmeyen hata',
};

// Başarı mesajları
export const SUCCESS_MESSAGES = {
  CONNECTED: 'Bağlandı',
  DISCONNECTED: 'Bağlantı kesildi',
  PRINT_STARTED: 'Yazdırma başladı',
  PRINT_COMPLETED: 'Yazdırma tamamlandı',
  SAVED: 'Kaydedildi',
  DELETED: 'Silindi',
  COPIED: 'Kopyalandı',
  PASTED: 'Yapıştırıldı',
  QUEUE_UPDATED: 'Kuyruk güncellendi',
};
