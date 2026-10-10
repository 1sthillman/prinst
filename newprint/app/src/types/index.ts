// ============================================
// MXW01 Print Pro - TypeScript Tipleri
// ============================================

export type PrintJobType = 
  | 'text' 
  | 'image' 
  | 'qr' 
  | 'barcode' 
  | 'table' 
  | 'separator' 
  | 'banner' 
  | 'box' 
  | 'feed'
  | 'sticker'
  | 'postit'
  | 'template';

export type AlignType = 'left' | 'center' | 'right';
export type SeparatorStyle = 'solid' | 'dashed' | 'dotted' | 'double' | 'thick';
export type BoxStyle = 'single' | 'double' | 'rounded';
export type BarcodeFormat = 'code128' | 'ean13' | 'ean8' | 'upc' | 'itf14' | 'code39';
export type DitherType = 'steinberg' | 'atkinson' | 'floyd' | 'none';
export type DitherMethod = 'none' | 'steinberg' | 'atkinson' | 'bayer4' | 'bayer8' | 'halftone' | 'threshold' | 'floyd-steinberg' | 'jarvis' | 'stucki' | 'burkes' | 'sierra' | 'two-row-sierra' | 'sierra-lite';
export type BannerDirection = 'ttb' | 'btt';

// Temel PrintJob arayüzü
export interface PrintJob {
  id: string;
  type: PrintJobType;
  name: string;
  content: unknown;
  createdAt: number;
  updatedAt: number;
  order: number;
}

// Metin işi
export interface TextJob {
  text: string;
  fontSize: number | 'auto';
  bold?: boolean;
  italic?: boolean;
  underline?: boolean;
  align?: AlignType;
  lineSpacing?: number;
  textColor?: string;
  background?: string;
  marginTop?: number;
  marginBottom?: number;
}

// Görsel işi
export interface ImageJob {
  imageData: string; // Base64
  originalWidth?: number;
  originalHeight?: number;
  crop?: {
    x: number;
    y: number;
    width: number;
    height: number;
  };
  rotate?: 0 | 90 | 180 | 270;
  scale?: number;
  brightness?: number;
  contrast?: number;
  gamma?: number;
  sharpness?: number;
  threshold?: number;
  flipH?: boolean;
  flipV?: boolean;
  invert?: boolean;
  dither?: DitherType;
  grayscale?: boolean;
  marginTop?: number;
  marginBottom?: number;
  fitToWidth?: boolean;
  align?: AlignType;
}

// QR Kod işi
export interface QRJob {
  data: string;
  size: number;
  align?: AlignType;
  label?: string;
  errorCorrectionLevel?: 'L' | 'M' | 'Q' | 'H';
  marginTop?: number;
  marginBottom?: number;
}

// Barkod işi
export interface BarcodeJob {
  data: string;
  format: BarcodeFormat;
  height: number;
  width?: number;
  showText?: boolean;
  align?: AlignType;
  marginTop?: number;
  marginBottom?: number;
}

// Tablo işi
export interface TableJob {
  rows: string[][];
  colWidths: number[];
  headerRow?: boolean;
  border?: boolean;
  zebra?: boolean;
  fontSize?: number;
  align?: AlignType;
  marginTop?: number;
  marginBottom?: number;
}

// Ayırıcı işi
export interface SeparatorJob {
  style: SeparatorStyle;
  thickness?: number;
  color?: string;
  marginTop?: number;
  marginBottom?: number;
}

// Pankart işi
export interface BannerJob {
  text: string;
  fontSize: number;
  bold?: boolean;
  direction: BannerDirection;
  background?: string;
  textColor?: string;
  border?: boolean;
  marginTop?: number;
  marginBottom?: number;
  repeat?: number; // Kaç kez tekrar edecek
}

// Kutu işi
export interface BoxJob {
  text: string;
  fontSize?: number;
  bold?: boolean;
  align?: AlignType;
  padding?: number;
  boxStyle: BoxStyle;
  lineSpacing?: number;
  background?: string;
  borderColor?: string;
  marginTop?: number;
  marginBottom?: number;
}

// Boş satır işi
export interface FeedJob {
  lines: number;
  lineHeight?: number;
}

// Çıkartma işi
export interface StickerJob {
  text?: string;
  imageData?: string;
  width: number;
  height: number;
  border?: boolean;
  borderRadius?: number;
  background?: string;
  fontSize?: number;
  align?: AlignType;
  rotate?: 0 | 90 | 180 | 270;
  marginTop?: number;
  marginBottom?: number;
}

// Post-it işi
export interface PostItJob {
  text: string;
  color?: 'yellow' | 'pink' | 'blue' | 'green' | 'orange';
  fontSize?: number;
  align?: AlignType;
  width?: number;
  height?: number;
  shadow?: boolean;
  marginTop?: number;
  marginBottom?: number;
}

// Şablon işi
export interface TemplateJob {
  templateId: string;
  templateName: string;
  variables: Record<string, string>;
  marginTop?: number;
  marginBottom?: number;
}

// Yazıcı ayarları
export interface PrinterSettings {
  deviceAddress?: string;
  deviceName?: string;
  paperWidth: 58 | 80;
  intensity: number; // 0x30 - 0xA0
  rowDelayMs: number;
  printJobByJob: boolean;
  autoFeed: boolean;
  feedLines: number;
  cutPaper: boolean;
  soundEnabled: boolean;
  vibrationEnabled: boolean;
  // Chunk-based printing ayarları
  chunkSize: number;      // Her chunk'ta kaç satır (5-20)
  chunkDelayMs: number;   // Her chunk arası bekleme (10-100ms)
}

// Uygulama ayarları
export interface AppSettings {
  theme: 'dark' | 'light' | 'auto';
  language: 'tr' | 'en';
  defaultFontSize: number;
  defaultPaperWidth: 58 | 80;
  autoSave: boolean;
  showGrid: boolean;
  gridSize: number;
  snapToGrid: boolean;
  defaultDither: DitherType;
  previewQuality: 'low' | 'medium' | 'high';
}

// Bluetooth cihazı
export interface BLEDevice {
  deviceId: string;
  name: string;
  rssi?: number;
  connected?: boolean;
}

// Yazıcı durumu
export interface PrinterState {
  isConnected: boolean;
  device: BLEDevice | null;
  isConnecting: boolean;
  isPrinting: boolean;
  printQueue: PrintJob[];
  currentJobIndex: number;
  progress: number;
  error: string | null;
  lastPrintTime: number | null;
}

// Uygulama durumu
export interface AppState {
  jobs: PrintJob[];
  selectedJobId: string | null;
  settings: PrinterSettings;
  appSettings: AppSettings;
  history: PrintHistoryItem[];
  templates: Template[];
  clipboard: PrintJob | null;
}

// Yazdırma geçmişi
export interface PrintHistoryItem {
  id: string;
  jobName: string;
  jobType: PrintJobType;
  printedAt: number;
  success: boolean;
  duration: number;
  pageCount: number;
}

// Şablon
export interface Template {
  id: string;
  name: string;
  description?: string;
  category: string;
  thumbnail?: string;
  jobs: PrintJob[];
  variables: TemplateVariable[];
  createdAt: number;
  updatedAt: number;
  isDefault?: boolean;
}

// Şablon değişkeni
export interface TemplateVariable {
  name: string;
  label: string;
  type: 'text' | 'number' | 'date' | 'image';
  defaultValue?: string;
  required?: boolean;
}

// ST (Otomatik Yazdırma) ayarları
export interface STSettings {
  enabled: boolean;
  firebaseConfig: {
    apiKey: string;
    authDomain: string;
    projectId: string;
    storageBucket: string;
    messagingSenderId: string;
    appId: string;
  };
  collectionPath: string;
  documentIdField: string;
  imageField: string;
  autoPrint: boolean;
  printDelay: number;
  deleteAfterPrint: boolean;
  maxQueueSize: number;
  
  // ✅ Görsel yazdırma ayarları
  imagePrintSettings: {
    rowDelayMs: number;        // Her satır arası bekleme (ms)
    chunkDelayMs: number;      // Her chunk arası bekleme (ms)
    density: number;            // Baskı yoğunluğu (0-100)
    threshold: number;          // Dithering eşiği (0-255)
    ditherAlgorithm: 'floyd-steinberg' | 'atkinson' | 'jarvis' | 'stucki' | 'burkes' | 'sierra' | 'two-row-sierra' | 'sierra-lite';
  };
}

// ST durumu
export interface STState {
  isEnabled: boolean;
  isConnected: boolean;
  queue: STQueueItem[];
  lastSyncTime: number | null;
  error: string | null;
}

// ST kuyruk öğesi
export interface STQueueItem {
  id: string;
  documentId: string;
  imageData: string;
  metadata?: Record<string, unknown>;
  receivedAt: number;
  printedAt?: number;
  status: 'pending' | 'printing' | 'completed' | 'error';
  errorMessage?: string;
}

// Editör durumu
export interface EditorState {
  zoom: number;
  pan: { x: number; y: number };
  selectedTool: 'select' | 'hand' | 'crop' | 'rotate';
  showRulers: boolean;
  showGrid: boolean;
  snapToGrid: boolean;
}

// Canvas öğesi (düzenleme için)
export interface CanvasItem {
  id: string;
  jobId: string;
  x: number;
  y: number;
  width: number;
  height: number;
  rotation: number;
  scaleX: number;
  scaleY: number;
  opacity: number;
  visible: boolean;
  locked: boolean;
  zIndex: number;
}

// Görsel efektler
export interface ImageEffects {
  brightness: number;
  contrast: number;
  saturation: number;
  gamma: number;
  sharpness: number;
  blur: number;
  threshold: number;
  invert: boolean;
  grayscale: boolean;
  sepia: boolean;
  hueRotate: number;
}

// Navigasyon öğesi
export interface NavItem {
  id: string;
  label: string;
  icon: string;
  path: string;
  badge?: number;
  disabled?: boolean;
}

// Toast bildirimi
export interface Toast {
  id: string;
  type: 'success' | 'error' | 'warning' | 'info';
  message: string;
  duration?: number;
}

// Dialog durumu
export interface DialogState {
  isOpen: boolean;
  type: 'confirm' | 'alert' | 'prompt' | 'custom';
  title?: string;
  message?: string;
  confirmText?: string;
  cancelText?: string;
  onConfirm?: () => void;
  onCancel?: () => void;
}
