import { useState, useRef, useCallback, useEffect } from 'react';
import { initializeApp } from 'firebase/app';
import { 
  getFirestore, 
  collection, 
  query, 
  where, 
  onSnapshot, 
  doc, 
  updateDoc, 
  deleteDoc,
  Timestamp,
  type QuerySnapshot,
  type DocumentData
} from 'firebase/firestore';
import type { STSettings, STQueueItem } from '@/types';

interface UseSTPrinterReturn {
  isEnabled: boolean;
  isConnected: boolean;
  queue: STQueueItem[];
  lastSyncTime: number | null;
  error: string | null;
  enable: () => Promise<boolean>;
  disable: () => void;
  connect: (settings: STSettings) => Promise<void>;
  disconnect: () => void;
  removeFromQueue: (id: string) => Promise<void>;
  clearQueue: () => void;
  getNextItem: () => STQueueItem | null;
  markAsPrinted: (id: string) => Promise<void>;
  markAsError: (id: string, error: string) => Promise<void>;
  retryItem: (id: string) => void;
}

export const useSTPrinter = (): UseSTPrinterReturn => {
  const [isEnabled, setIsEnabled] = useState(false);
  const [isConnected, setIsConnected] = useState(false);
  const [queue, setQueue] = useState<STQueueItem[]>([]);
  const [lastSyncTime, setLastSyncTime] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const unsubscribeRef = useRef<(() => void) | null>(null);
  const dbRef = useRef<ReturnType<typeof getFirestore> | null>(null);
  const settingsRef = useRef<STSettings | null>(null);

  // ST'yi etkinleştir
  const enable = useCallback(async (): Promise<boolean> => {
    setIsEnabled(true);
    return true;
  }, []);

  // ST'yi devre dışı bırak
  const disable = useCallback(() => {
    setIsEnabled(false);
    disconnect();
  }, []);

  // Firebase'e bağlan
  const connect = useCallback(async (settings: STSettings): Promise<void> => {
    if (!settings.enabled) {
      setError('ST devre dışı');
      return;
    }

    if (!settings.firebaseConfig.apiKey) {
      setError('Firebase yapılandırması eksik');
      return;
    }

    setError(null);
    settingsRef.current = settings;

    try {
      // Firebase'i başlat
      const app = initializeApp(settings.firebaseConfig);
      const db = getFirestore(app);
      dbRef.current = db;

      // Koleksiyonu dinle
      const q = query(
        collection(db, settings.collectionPath),
        where('status', '==', 'pending')
      );

      const unsubscribe = onSnapshot(
        q,
        (snapshot: QuerySnapshot<DocumentData>) => {
          const items: STQueueItem[] = [];
          
          snapshot.docChanges().forEach((change) => {
            const data = change.doc.data();
            
            if (change.type === 'added' || change.type === 'modified') {
              const item: STQueueItem = {
                id: change.doc.id,
                documentId: data[settings.documentIdField] || change.doc.id,
                imageData: data[settings.imageField],
                metadata: data,
                receivedAt: Date.now(),
                status: 'pending',
              };
              items.push(item);
            }
          });

          setQueue((prev) => {
            const newQueue = [...prev];
            items.forEach((item) => {
              const existingIndex = newQueue.findIndex((q) => q.id === item.id);
              if (existingIndex >= 0) {
                newQueue[existingIndex] = item;
              } else {
                newQueue.push(item);
              }
            });
            return newQueue;
          });

          setLastSyncTime(Date.now());
          setIsConnected(true);
        },
        (err) => {
          setError('Firebase dinleme hatası: ' + err.message);
          setIsConnected(false);
        }
      );

      unsubscribeRef.current = unsubscribe;
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Bağlantı hatası';
      setError(message);
      setIsConnected(false);
      throw err;
    }
  }, []);

  // Bağlantıyı kes
  const disconnect = useCallback((): void => {
    if (unsubscribeRef.current) {
      unsubscribeRef.current();
      unsubscribeRef.current = null;
    }
    dbRef.current = null;
    setIsConnected(false);
    setQueue([]);
  }, []);

  // Kuyruktan kaldır
  const removeFromQueue = useCallback(async (id: string): Promise<void> => {
    const settings = settingsRef.current;
    if (!settings || !dbRef.current) return;

    try {
      const docRef = doc(dbRef.current, settings.collectionPath, id);
      await deleteDoc(docRef);
      setQueue((prev) => prev.filter((item) => item.id !== id));
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Silme hatası';
      setError(message);
      throw err;
    }
  }, []);

  // Kuyruğu temizle
  const clearQueue = useCallback((): void => {
    setQueue([]);
  }, []);

  // Sonraki öğeyi al
  const getNextItem = useCallback((): STQueueItem | null => {
    const pendingItems = queue.filter((item) => item.status === 'pending');
    return pendingItems.length > 0 ? pendingItems[0] : null;
  }, [queue]);

  // Yazdırıldı olarak işaretle
  const markAsPrinted = useCallback(async (id: string): Promise<void> => {
    const settings = settingsRef.current;
    if (!settings || !dbRef.current) return;

    try {
      const docRef = doc(dbRef.current, settings.collectionPath, id);
      
      if (settings.deleteAfterPrint) {
        await deleteDoc(docRef);
        setQueue((prev) => prev.filter((item) => item.id !== id));
      } else {
        await updateDoc(docRef, {
          status: 'printed',
          printedAt: Timestamp.now(),
        });
        setQueue((prev) =>
          prev.map((item) =>
            item.id === id
              ? { ...item, status: 'completed', printedAt: Date.now() }
              : item
          )
        );
      }
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Güncelleme hatası';
      setError(message);
      throw err;
    }
  }, []);

  // Hata olarak işaretle
  const markAsError = useCallback(async (id: string, errorMessage: string): Promise<void> => {
    const settings = settingsRef.current;
    if (!settings || !dbRef.current) return;

    try {
      const docRef = doc(dbRef.current, settings.collectionPath, id);
      await updateDoc(docRef, {
        status: 'error',
        error: errorMessage,
        errorAt: Timestamp.now(),
      });
      setQueue((prev) =>
        prev.map((item) =>
          item.id === id
            ? { ...item, status: 'error', errorMessage }
            : item
        )
      );
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Güncelleme hatası';
      setError(message);
      throw err;
    }
  }, []);

  // Öğeyi yeniden dene
  const retryItem = useCallback((id: string): void => {
    setQueue((prev) =>
      prev.map((item) =>
        item.id === id
          ? { ...item, status: 'pending', errorMessage: undefined }
          : item
      )
    );
  }, []);

  // Temizlik
  useEffect(() => {
    return () => {
      disconnect();
    };
  }, [disconnect]);

  return {
    isEnabled,
    isConnected,
    queue,
    lastSyncTime,
    error,
    enable,
    disable,
    connect,
    disconnect,
    removeFromQueue,
    clearQueue,
    getNextItem,
    markAsPrinted,
    markAsError,
    retryItem,
  };
};
