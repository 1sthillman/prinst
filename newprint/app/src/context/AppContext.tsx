// ============================================
// MXW01 Print Pro - App Context (Düzeltilmiş)
// ============================================

import React, { createContext, useContext, useReducer, useCallback, useEffect, useState, type ReactNode } from 'react';
import type { 
  PrintJob, PrinterSettings, AppSettings, BLEDevice, 
  PrintHistoryItem, Template, STSettings, STQueueItem 
} from '@/types';
import { 
  DEFAULT_PRINTER_SETTINGS, DEFAULT_APP_SETTINGS, DEFAULT_ST_SETTINGS,
  STORAGE_KEYS 
} from '@/lib/constants';
import { 
  getAllJobs, saveJob, deleteJob as deleteJobDB, clearAllJobs, updateJobOrder,
  getAllTemplates, saveTemplate, deleteTemplate as deleteTemplateDB,
  getPrinterSettings, savePrinterSettings,
  getAppSettings, saveAppSettings,
  getSTSettings, saveSTSettings,
  getAllHistory
} from '@/lib/database';
import { toast } from 'sonner';

// ============================================
// State Tipleri
// ============================================

interface AppState {
  // Yazıcı durumu
  printer: {
    isConnected: boolean;
    device: BLEDevice | null;
    isConnecting: boolean;
    isPrinting: boolean;
    progress: number;
    error: string | null;
  };
  
  // İçerikler
  jobs: PrintJob[];
  selectedJobId: string | null;
  
  // Ayarlar
  printerSettings: PrinterSettings;
  appSettings: AppSettings;
  stSettings: STSettings;
  
  // Geçmiş ve şablonlar
  history: PrintHistoryItem[];
  templates: Template[];
  
  // ST durumu
  st: {
    isEnabled: boolean;
    isConnected: boolean;
    queue: STQueueItem[];
    lastSyncTime: number | null;
    error: string | null;
  };
  
  // YouTube durumu
  youtube: {
    isMonitoring: boolean;
    url: string;
    status: string;
    totalToday: number;
    countToday: number;
    error: string | null;
  };
  
  // UI durumu
  ui: {
    isLoading: boolean;
    toast: { id: string; type: 'success' | 'error' | 'warning' | 'info'; message: string } | null;
    showPreview: boolean;
    editMode: boolean;
  };
  
  // Tema
  theme: 'dark' | 'light' | 'auto';
}

// ============================================
// Başlangıç State'i
// ============================================

const initialState: AppState = {
  printer: {
    isConnected: false,
    device: null,
    isConnecting: false,
    isPrinting: false,
    progress: 0,
    error: null,
  },
  jobs: [],
  selectedJobId: null,
  printerSettings: DEFAULT_PRINTER_SETTINGS,
  appSettings: DEFAULT_APP_SETTINGS,
  stSettings: DEFAULT_ST_SETTINGS,
  history: [],
  templates: [],
  st: {
    isEnabled: false,
    isConnected: false,
    queue: [],
    lastSyncTime: null,
    error: null,
  },
  youtube: {
    isMonitoring: false,
    url: '',
    status: '',
    totalToday: 0,
    countToday: 0,
    error: null,
  },
  ui: {
    isLoading: true,
    toast: null,
    showPreview: true,
    editMode: false,
  },
  theme: 'dark',
};

// ============================================
// Action Tipleri
// ============================================

type AppAction =
  // Init
  | { type: 'INIT_STATE'; payload: Partial<AppState> }
  
  // Yazıcı actions
  | { type: 'PRINTER_CONNECT_START' }
  | { type: 'PRINTER_CONNECT_SUCCESS'; payload: BLEDevice }
  | { type: 'PRINTER_CONNECT_ERROR'; payload: string }
  | { type: 'PRINTER_DISCONNECT' }
  | { type: 'PRINTER_PRINT_START' }
  | { type: 'PRINTER_PRINT_PROGRESS'; payload: number }
  | { type: 'PRINTER_PRINT_SUCCESS' }
  | { type: 'PRINTER_PRINT_ERROR'; payload: string }
  
  // Job actions
  | { type: 'JOB_ADD'; payload: PrintJob }
  | { type: 'JOB_UPDATE'; payload: { id: string; updates: Partial<PrintJob> } }
  | { type: 'JOB_DELETE'; payload: string }
  | { type: 'JOB_REORDER'; payload: PrintJob[] }
  | { type: 'JOB_SELECT'; payload: string | null }
  | { type: 'JOB_CLEAR' }
  | { type: 'JOB_CLEAR_ALL' }
  | { type: 'JOBS_LOADED'; payload: PrintJob[] }
  
  // Settings actions
  | { type: 'PRINTER_SETTINGS_UPDATE'; payload: Partial<PrinterSettings> }
  | { type: 'APP_SETTINGS_UPDATE'; payload: Partial<AppSettings> }
  | { type: 'ST_SETTINGS_UPDATE'; payload: STSettings } // Tam obje
  
  // History actions
  | { type: 'HISTORY_ADD'; payload: PrintHistoryItem }
  | { type: 'HISTORY_CLEAR' }
  | { type: 'HISTORY_LOADED'; payload: PrintHistoryItem[] }
  
  // Template actions
  | { type: 'TEMPLATE_ADD'; payload: Template }
  | { type: 'TEMPLATE_UPDATE'; payload: { id: string; updates: Partial<Template> } }
  | { type: 'TEMPLATE_DELETE'; payload: string }
  | { type: 'TEMPLATES_LOADED'; payload: Template[] }
  
  // ST actions
  | { type: 'ST_ENABLE'; payload: boolean }
  | { type: 'ST_CONNECT_SUCCESS' }
  | { type: 'ST_CONNECT_ERROR'; payload: string }
  | { type: 'ST_QUEUE_ADD'; payload: STQueueItem }
  | { type: 'ST_QUEUE_UPDATE'; payload: { id: string; updates: Partial<STQueueItem> } }
  | { type: 'ST_QUEUE_REMOVE'; payload: string }
  | { type: 'ST_QUEUE_CLEAR' }
  
  // YouTube actions
  | { type: 'YOUTUBE_START_MONITORING'; payload: string }
  | { type: 'YOUTUBE_STOP_MONITORING' }
  | { type: 'YOUTUBE_UPDATE_STATUS'; payload: string }
  | { type: 'YOUTUBE_UPDATE_STATS'; payload: { totalToday: number; countToday: number } }
  | { type: 'YOUTUBE_SET_ERROR'; payload: string | null }
  
  // Theme actions
  | { type: 'THEME_SET'; payload: 'dark' | 'light' | 'auto' }
  
  // UI actions
  | { type: 'UI_SET_LOADING'; payload: boolean }
  | { type: 'UI_SHOW_TOAST'; payload: { type: 'success' | 'error' | 'warning' | 'info'; message: string } }
  | { type: 'UI_HIDE_TOAST' }
  | { type: 'UI_TOGGLE_PREVIEW' }
  | { type: 'UI_SET_EDIT_MODE'; payload: boolean };

// ============================================
// Reducer
// ============================================

const appReducer = (state: AppState, action: AppAction): AppState => {
  switch (action.type) {
    case 'INIT_STATE':
      return { ...state, ...action.payload };
    
    // Yazıcı
    case 'PRINTER_CONNECT_START':
      return { ...state, printer: { ...state.printer, isConnecting: true, error: null } };
    case 'PRINTER_CONNECT_SUCCESS':
      return { 
        ...state, 
        printer: { 
          ...state.printer, 
          isConnected: true, 
          device: action.payload,
          isConnecting: false,
          error: null 
        } 
      };
    case 'PRINTER_CONNECT_ERROR':
      return { 
        ...state, 
        printer: { 
          ...state.printer, 
          isConnected: false, 
          isConnecting: false,
          error: action.payload 
        } 
      };
    case 'PRINTER_DISCONNECT':
      return { 
        ...state, 
        printer: { 
          ...state.printer, 
          isConnected: false, 
          device: null,
          error: null 
        } 
      };
    case 'PRINTER_PRINT_START':
      return { ...state, printer: { ...state.printer, isPrinting: true, progress: 0 } };
    case 'PRINTER_PRINT_PROGRESS':
      return { ...state, printer: { ...state.printer, progress: action.payload } };
    case 'PRINTER_PRINT_SUCCESS':
      return { ...state, printer: { ...state.printer, isPrinting: false, progress: 100 } };
    case 'PRINTER_PRINT_ERROR':
      return { ...state, printer: { ...state.printer, isPrinting: false, error: action.payload } };
    
    // Jobs
    case 'JOB_ADD':
      return { ...state, jobs: [...state.jobs, action.payload] };
    case 'JOB_UPDATE':
      return {
        ...state,
        jobs: state.jobs.map(job =>
          job.id === action.payload.id ? { ...job, ...action.payload.updates } : job
        ),
      };
    case 'JOB_DELETE':
      return { ...state, jobs: state.jobs.filter(job => job.id !== action.payload) };
    case 'JOB_REORDER':
      return { ...state, jobs: action.payload };
    case 'JOB_SELECT':
      return { ...state, selectedJobId: action.payload };
    case 'JOB_CLEAR':
      return { ...state, jobs: [], selectedJobId: null };
    case 'JOB_CLEAR_ALL':
      return { ...state, jobs: [], selectedJobId: null };
    case 'JOBS_LOADED':
      return { ...state, jobs: action.payload };
    
    // Settings
    case 'PRINTER_SETTINGS_UPDATE':
      return { ...state, printerSettings: { ...state.printerSettings, ...action.payload } };
    case 'APP_SETTINGS_UPDATE':
      return { ...state, appSettings: { ...state.appSettings, ...action.payload } };
    case 'ST_SETTINGS_UPDATE':
      // Deep merge için özel işlem - payload zaten tam STSettings objesi
      console.log('⚙️ [Reducer] ST_SETTINGS_UPDATE action:', action.payload);
      return { ...state, stSettings: action.payload };
    
    // History
    case 'HISTORY_ADD':
      return { ...state, history: [action.payload, ...state.history].slice(0, 100) };
    case 'HISTORY_CLEAR':
      return { ...state, history: [] };
    case 'HISTORY_LOADED':
      return { ...state, history: action.payload };
    
    // Templates
    case 'TEMPLATE_ADD':
      return { ...state, templates: [...state.templates, action.payload] };
    case 'TEMPLATE_UPDATE':
      return {
        ...state,
        templates: state.templates.map(template =>
          template.id === action.payload.id ? { ...template, ...action.payload.updates } : template
        ),
      };
    case 'TEMPLATE_DELETE':
      return { ...state, templates: state.templates.filter(template => template.id !== action.payload) };
    case 'TEMPLATES_LOADED':
      return { ...state, templates: action.payload };
    
    // Theme
    case 'THEME_SET':
      return { ...state, theme: action.payload };
    
    // ST
    case 'ST_ENABLE':
      return { ...state, st: { ...state.st, isEnabled: action.payload } };
    case 'ST_CONNECT_SUCCESS':
      return { ...state, st: { ...state.st, isConnected: true, error: null } };
    case 'ST_CONNECT_ERROR':
      return { ...state, st: { ...state.st, isConnected: false, error: action.payload } };
    case 'ST_QUEUE_ADD':
      return { ...state, st: { ...state.st, queue: [...state.st.queue, action.payload] } };
    case 'ST_QUEUE_UPDATE':
      return {
        ...state,
        st: {
          ...state.st,
          queue: state.st.queue.map(item =>
            item.id === action.payload.id ? { ...item, ...action.payload.updates } : item
          ),
        },
      };
    case 'ST_QUEUE_REMOVE':
      return {
        ...state,
        st: { ...state.st, queue: state.st.queue.filter(item => item.id !== action.payload) },
      };
    case 'ST_QUEUE_CLEAR':
      return { ...state, st: { ...state.st, queue: [] } };
    
    // YouTube
    case 'YOUTUBE_START_MONITORING':
      return { 
        ...state, 
        youtube: { 
          ...state.youtube, 
          isMonitoring: true, 
          url: action.payload, 
          error: null,
          totalToday: 0,
          countToday: 0,
          status: 'Başlatılıyor...'
        } 
      };
    case 'YOUTUBE_STOP_MONITORING':
      return { 
        ...state, 
        youtube: { 
          ...state.youtube, 
          isMonitoring: false, 
          status: '',
          error: null
        } 
      };
    case 'YOUTUBE_UPDATE_STATUS':
      return { 
        ...state, 
        youtube: { 
          ...state.youtube, 
          status: action.payload 
        } 
      };
    case 'YOUTUBE_UPDATE_STATS':
      return { 
        ...state, 
        youtube: { 
          ...state.youtube, 
          totalToday: action.payload.totalToday,
          countToday: action.payload.countToday
        } 
      };
    case 'YOUTUBE_SET_ERROR':
      return { 
        ...state, 
        youtube: { 
          ...state.youtube, 
          error: action.payload 
        } 
      };
    
    // UI
    case 'UI_SET_LOADING':
      return { ...state, ui: { ...state.ui, isLoading: action.payload } };
    case 'UI_SHOW_TOAST':
      return { 
        ...state, 
        ui: { 
          ...state.ui, 
          toast: { 
            id: Date.now().toString(), 
            type: action.payload.type, 
            message: action.payload.message 
          } 
        } 
      };
    case 'UI_HIDE_TOAST':
      return { ...state, ui: { ...state.ui, toast: null } };
    case 'UI_TOGGLE_PREVIEW':
      return { ...state, ui: { ...state.ui, showPreview: !state.ui.showPreview } };
    case 'UI_SET_EDIT_MODE':
      return { ...state, ui: { ...state.ui, editMode: action.payload } };
    
    default:
      return state;
  }
};

// ============================================
// Context
// ============================================

interface AppContextType {
  state: AppState;
  dispatch: React.Dispatch<AppAction>;
  
  // Helper fonksiyonlar
  addJob: (job: Omit<PrintJob, 'id' | 'createdAt' | 'updatedAt' | 'order'>) => Promise<void>;
  updateJob: (id: string, updates: Partial<PrintJob>) => Promise<void>;
  deleteJob: (id: string) => Promise<void>;
  reorderJobs: (jobs: PrintJob[]) => Promise<void>;
  selectJob: (id: string | null) => void;
  clearJobs: () => Promise<void>;
  
  updatePrinterSettings: (settings: Partial<PrinterSettings>) => Promise<void>;
  updateAppSettings: (settings: Partial<AppSettings>) => Promise<void>;
  updateSTSettings: (settings: Partial<STSettings>) => Promise<void>;
  setTheme: (theme: 'dark' | 'light' | 'auto') => void;
  
  addTemplate: (template: Omit<Template, 'id' | 'createdAt' | 'updatedAt'>) => Promise<void>;
  deleteTemplate: (id: string) => Promise<void>;
  
  showToast: (type: 'success' | 'error' | 'warning' | 'info', message: string) => void;
  hideToast: () => void;
  
  // Yükleme durumu
  isInitialized: boolean;
}

const AppContext = createContext<AppContextType | undefined>(undefined);

// ============================================
// Provider
// ============================================

export const AppProvider: React.FC<{ children: ReactNode }> = ({ children }) => {
  const [state, dispatch] = useReducer(appReducer, initialState);
  const [isInitialized, setIsInitialized] = useState(false);
  
  // Başlangıçta verileri yükle
  useEffect(() => {
    const loadData = async () => {
      try {
        dispatch({ type: 'UI_SET_LOADING', payload: true });
        
        // Veritabanından verileri yükle
        const [jobs, templates, history, printerSettings, appSettings, stSettings] = await Promise.all([
          getAllJobs(),
          getAllTemplates(),
          getAllHistory(),
          getPrinterSettings(),
          getAppSettings(),
          getSTSettings(),
        ]);
        
        dispatch({ type: 'JOBS_LOADED', payload: jobs });
        dispatch({ type: 'TEMPLATES_LOADED', payload: templates });
        dispatch({ type: 'HISTORY_LOADED', payload: history });
        
        if (printerSettings) {
          dispatch({ type: 'PRINTER_SETTINGS_UPDATE', payload: printerSettings });
        }
        if (appSettings) {
          dispatch({ type: 'APP_SETTINGS_UPDATE', payload: appSettings });
        }
        if (stSettings) {
          dispatch({ type: 'ST_SETTINGS_UPDATE', payload: stSettings });
        }
        
        // Temayı yükle
        const storedTheme = localStorage.getItem(STORAGE_KEYS.THEME) as 'dark' | 'light' | 'auto' | null;
        if (storedTheme) {
          dispatch({ type: 'THEME_SET', payload: storedTheme });
        }
        
        setIsInitialized(true);
      } catch (error) {
        console.error('Veri yükleme hatası:', error);
        toast.error('Veriler yüklenirken hata oluştu');
      } finally {
        dispatch({ type: 'UI_SET_LOADING', payload: false });
      }
    };
    
    loadData();
  }, []);
  
  // Jobs değiştiğinde kaydet
  useEffect(() => {
    if (isInitialized) {
      const saveJobs = async () => {
        await clearAllJobs();
        for (const job of state.jobs) {
          await saveJob(job);
        }
      };
      saveJobs();
    }
  }, [state.jobs, isInitialized]);
  
  // Ayarlar değiştiğinde kaydet
  useEffect(() => {
    if (isInitialized) {
      savePrinterSettings(state.printerSettings);
    }
  }, [state.printerSettings, isInitialized]);
  
  useEffect(() => {
    if (isInitialized) {
      saveAppSettings(state.appSettings);
    }
  }, [state.appSettings, isInitialized]);
  
  useEffect(() => {
    if (isInitialized) {
      console.log('💾 [AppContext] ST ayarları kaydediliyor:', state.stSettings);
      saveSTSettings(state.stSettings);
    }
  }, [state.stSettings, isInitialized]);
  
  // Helper fonksiyonlar
  const addJob = useCallback(async (job: Omit<PrintJob, 'id' | 'createdAt' | 'updatedAt' | 'order'>) => {
    const newJob: PrintJob = {
      ...job,
      id: Date.now().toString(),
      createdAt: Date.now(),
      updatedAt: Date.now(),
      order: state.jobs.length,
    };
    dispatch({ type: 'JOB_ADD', payload: newJob });
    await saveJob(newJob);
  }, [state.jobs.length]);
  
  const updateJob = useCallback(async (id: string, updates: Partial<PrintJob>) => {
    // DÜZELTME: Önce dispatch et, sonra kaydet
    const updatedJob = { ...updates, updatedAt: Date.now() };
    dispatch({ type: 'JOB_UPDATE', payload: { id, updates: updatedJob } });
    
    // Güncellenmiş job'ı kaydet - state'ten değil, dispatch'ten sonra
    // setTimeout ile bir sonraki tick'te kaydet ki state güncellenmiş olsun
    setTimeout(async () => {
      const job = state.jobs.find(j => j.id === id);
      if (job) {
        await saveJob({ ...job, ...updatedJob });
      }
    }, 0);
  }, [state.jobs]);
  
  const deleteJob = useCallback(async (id: string) => {
    dispatch({ type: 'JOB_DELETE', payload: id });
    await deleteJobDB(id);
  }, []);
  
  const reorderJobs = useCallback(async (jobs: PrintJob[]) => {
    const reordered = jobs.map((job, index) => ({ ...job, order: index }));
    dispatch({ type: 'JOB_REORDER', payload: reordered });
    await updateJobOrder(reordered);
  }, []);
  
  const selectJob = useCallback((id: string | null) => {
    dispatch({ type: 'JOB_SELECT', payload: id });
  }, []);
  
  const clearJobs = useCallback(async () => {
    dispatch({ type: 'JOB_CLEAR' });
    await clearAllJobs();
  }, []);
  
  const updatePrinterSettings = useCallback(async (settings: Partial<PrinterSettings>) => {
    dispatch({ type: 'PRINTER_SETTINGS_UPDATE', payload: settings });
  }, []);
  
  const updateAppSettings = useCallback(async (settings: Partial<AppSettings>) => {
    dispatch({ type: 'APP_SETTINGS_UPDATE', payload: settings });
  }, []);
  
  const updateSTSettings = useCallback(async (settings: Partial<STSettings>) => {
    console.log('🔧 [AppContext] updateSTSettings çağrıldı');
    console.log('🔧 [AppContext] Gelen settings:', settings);
    console.log('🔧 [AppContext] Mevcut stSettings:', state.stSettings);
    
    // Deep merge için imagePrintSettings'i özel olarak ele al
    const newSettings: STSettings = {
      ...state.stSettings,
      ...settings,
      imagePrintSettings: {
        ...state.stSettings.imagePrintSettings,
        ...(settings.imagePrintSettings || {})
      }
    };
    
    console.log('🔧 [AppContext] Yeni merged settings:', newSettings);
    dispatch({ type: 'ST_SETTINGS_UPDATE', payload: newSettings });
  }, [state.stSettings]);
  
  const setTheme = useCallback((theme: 'dark' | 'light' | 'auto') => {
    dispatch({ type: 'THEME_SET', payload: theme });
    localStorage.setItem(STORAGE_KEYS.THEME, theme);
  }, []);
  
  const addTemplate = useCallback(async (template: Omit<Template, 'id' | 'createdAt' | 'updatedAt'>) => {
    const newTemplate: Template = {
      ...template,
      id: Date.now().toString(),
      createdAt: Date.now(),
      updatedAt: Date.now(),
    };
    dispatch({ type: 'TEMPLATE_ADD', payload: newTemplate });
    await saveTemplate(newTemplate);
  }, []);
  
  const deleteTemplate = useCallback(async (id: string) => {
    dispatch({ type: 'TEMPLATE_DELETE', payload: id });
    await deleteTemplateDB(id);
  }, []);
  
  const showToast = useCallback((type: 'success' | 'error' | 'warning' | 'info', message: string) => {
    dispatch({ type: 'UI_SHOW_TOAST', payload: { type, message } });
    toast[type](message);
    setTimeout(() => dispatch({ type: 'UI_HIDE_TOAST' }), 3000);
  }, []);
  
  const hideToast = useCallback(() => {
    dispatch({ type: 'UI_HIDE_TOAST' });
  }, []);
  
  return (
    <AppContext.Provider
      value={{
        state,
        dispatch,
        addJob,
        updateJob,
        deleteJob,
        reorderJobs,
        selectJob,
        clearJobs,
        updatePrinterSettings,
        updateAppSettings,
        updateSTSettings,
        setTheme,
        addTemplate,
        deleteTemplate,
        showToast,
        hideToast,
        isInitialized,
      }}
    >
      {children}
    </AppContext.Provider>
  );
};

// ============================================
// Hook
// ============================================

export const useApp = (): AppContextType => {
  const context = useContext(AppContext);
  if (context === undefined) {
    throw new Error('useApp must be used within an AppProvider');
  }
  return context;
};
