// ============================================
// MXW01 Print Pro - SQL/IndexedDB Veritabanı
// ============================================

import localforage from 'localforage';
import type { PrintJob, Template, PrintHistoryItem, PrinterSettings, AppSettings, STSettings } from '@/types';

// Veritabanı instance'ları
const jobsDB = localforage.createInstance({
  name: 'MXW01PrintPro',
  storeName: 'jobs',
  description: 'Print jobs storage'
});

const templatesDB = localforage.createInstance({
  name: 'MXW01PrintPro',
  storeName: 'templates',
  description: 'Templates storage'
});

const historyDB = localforage.createInstance({
  name: 'MXW01PrintPro',
  storeName: 'history',
  description: 'Print history storage'
});

const settingsDB = localforage.createInstance({
  name: 'MXW01PrintPro',
  storeName: 'settings',
  description: 'Settings storage'
});

// ============================================
// Jobs (İşler) İşlemleri
// ============================================

export const getAllJobs = async (): Promise<PrintJob[]> => {
  const jobs: PrintJob[] = [];
  await jobsDB.iterate<PrintJob, void>((value) => {
    jobs.push(value);
  });
  return jobs.sort((a, b) => a.order - b.order);
};

export const getJobById = async (id: string): Promise<PrintJob | null> => {
  return await jobsDB.getItem<PrintJob>(id);
};

export const saveJob = async (job: PrintJob): Promise<void> => {
  await jobsDB.setItem(job.id, job);
};

export const deleteJob = async (id: string): Promise<void> => {
  await jobsDB.removeItem(id);
};

export const clearAllJobs = async (): Promise<void> => {
  await jobsDB.clear();
};

export const updateJobOrder = async (jobs: PrintJob[]): Promise<void> => {
  for (let i = 0; i < jobs.length; i++) {
    const job = { ...jobs[i], order: i };
    await jobsDB.setItem(job.id, job);
  }
};

// ============================================
// Templates (Şablonlar) İşlemleri
// ============================================

export const getAllTemplates = async (): Promise<Template[]> => {
  const templates: Template[] = [];
  await templatesDB.iterate<Template, void>((value) => {
    templates.push(value);
  });
  return templates.sort((a, b) => b.updatedAt - a.updatedAt);
};

export const getTemplatesByCategory = async (category: string): Promise<Template[]> => {
  const all = await getAllTemplates();
  return category === 'Tümü' ? all : all.filter(t => t.category === category);
};

export const getTemplateById = async (id: string): Promise<Template | null> => {
  return await templatesDB.getItem<Template>(id);
};

export const saveTemplate = async (template: Template): Promise<void> => {
  await templatesDB.setItem(template.id, { ...template, updatedAt: Date.now() });
};

export const deleteTemplate = async (id: string): Promise<void> => {
  await templatesDB.removeItem(id);
};

export const clearAllTemplates = async (): Promise<void> => {
  await templatesDB.clear();
};

// ============================================
// History (Geçmiş) İşlemleri
// ============================================

export const getAllHistory = async (): Promise<PrintHistoryItem[]> => {
  const history: PrintHistoryItem[] = [];
  await historyDB.iterate<PrintHistoryItem, void>((value) => {
    history.push(value);
  });
  return history.sort((a, b) => b.printedAt - a.printedAt);
};

export const addHistoryItem = async (item: PrintHistoryItem): Promise<void> => {
  await historyDB.setItem(item.id, item);
};

export const deleteHistoryItem = async (id: string): Promise<void> => {
  await historyDB.removeItem(id);
};

export const clearAllHistory = async (): Promise<void> => {
  await historyDB.clear();
};

export const getHistoryStats = async (): Promise<{
  totalPrints: number;
  successfulPrints: number;
  failedPrints: number;
  totalPages: number;
}> => {
  const history = await getAllHistory();
  return {
    totalPrints: history.length,
    successfulPrints: history.filter(h => h.success).length,
    failedPrints: history.filter(h => !h.success).length,
    totalPages: history.reduce((sum, h) => sum + h.pageCount, 0),
  };
};

// ============================================
// Settings (Ayarlar) İşlemleri
// ============================================

export const getPrinterSettings = async (): Promise<PrinterSettings | null> => {
  return await settingsDB.getItem<PrinterSettings>('printerSettings');
};

export const savePrinterSettings = async (settings: PrinterSettings): Promise<void> => {
  await settingsDB.setItem('printerSettings', settings);
};

export const getAppSettings = async (): Promise<AppSettings | null> => {
  return await settingsDB.getItem<AppSettings>('appSettings');
};

export const saveAppSettings = async (settings: AppSettings): Promise<void> => {
  await settingsDB.setItem('appSettings', settings);
};

export const getSTSettings = async (): Promise<STSettings | null> => {
  return await settingsDB.getItem<STSettings>('stSettings');
};

export const saveSTSettings = async (settings: STSettings): Promise<void> => {
  await settingsDB.setItem('stSettings', settings);
};

export const getLastConnectedDevice = async (): Promise<{ deviceId: string; deviceName: string } | null> => {
  return await settingsDB.getItem('lastConnectedDevice');
};

export const saveLastConnectedDevice = async (device: { deviceId: string; deviceName: string } | null): Promise<void> => {
  if (device) {
    await settingsDB.setItem('lastConnectedDevice', device);
  } else {
    await settingsDB.removeItem('lastConnectedDevice');
  }
};

// ============================================
// Import/Export İşlemleri
// ============================================

export const exportAllData = async (): Promise<string> => {
  const data = {
    jobs: await getAllJobs(),
    templates: await getAllTemplates(),
    history: await getAllHistory(),
    printerSettings: await getPrinterSettings(),
    appSettings: await getAppSettings(),
    stSettings: await getSTSettings(),
    exportedAt: Date.now(),
  };
  return JSON.stringify(data, null, 2);
};

export const importAllData = async (jsonData: string): Promise<boolean> => {
  try {
    const data = JSON.parse(jsonData);
    
    if (data.jobs) {
      await clearAllJobs();
      for (const job of data.jobs) {
        await saveJob(job);
      }
    }
    
    if (data.templates) {
      await clearAllTemplates();
      for (const template of data.templates) {
        await saveTemplate(template);
      }
    }
    
    if (data.history) {
      await clearAllHistory();
      for (const item of data.history) {
        await addHistoryItem(item);
      }
    }
    
    if (data.printerSettings) {
      await savePrinterSettings(data.printerSettings);
    }
    
    if (data.appSettings) {
      await saveAppSettings(data.appSettings);
    }
    
    if (data.stSettings) {
      await saveSTSettings(data.stSettings);
    }
    
    return true;
  } catch {
    return false;
  }
};

// ============================================
// Veritabanı Yönetimi
// ============================================

export const clearAllData = async (): Promise<void> => {
  await jobsDB.clear();
  await templatesDB.clear();
  await historyDB.clear();
  await settingsDB.clear();
};

export const getDatabaseSize = async (): Promise<{
  jobs: number;
  templates: number;
  history: number;
  settings: number;
  total: number;
}> => {
  let jobs = 0;
  let templates = 0;
  let history = 0;
  let settings = 0;

  await jobsDB.iterate((value) => {
    jobs += JSON.stringify(value).length;
  });
  
  await templatesDB.iterate((value) => {
    templates += JSON.stringify(value).length;
  });
  
  await historyDB.iterate((value) => {
    history += JSON.stringify(value).length;
  });
  
  await settingsDB.iterate((value) => {
    settings += JSON.stringify(value).length;
  });

  return {
    jobs,
    templates,
    history,
    settings,
    total: jobs + templates + history + settings,
  };
};
