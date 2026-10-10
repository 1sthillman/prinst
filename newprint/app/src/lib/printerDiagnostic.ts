// ============================================
// YAZICI TEŞHİS ARACI
// Bu dosyayı geçici olarak çalıştırın.
// Logcat'te tam olarak kaçıncı satırda
// durduğunu göreceksiniz.
// ============================================

import { BleClient, numbersToDataView } from '@capacitor-community/bluetooth-le';

const SERVICE_UUID   = '0000ae30-0000-1000-8000-00805f9b34fb';
const CMD_CHAR_UUID  = '0000ae01-0000-1000-8000-00805f9b34fb';
const DATA_CHAR_UUID = '0000ae03-0000-1000-8000-00805f9b34fb';

const sleep = (ms: number) => new Promise<void>(r => setTimeout(r, ms));

/**
 * KULLANIM:
 *
 * import { runPrinterDiagnostic } from '@/lib/printerDiagnostic';
 *
 * // Bağlandıktan sonra çağır:
 * await runPrinterDiagnostic(deviceId);
 *
 * Logcat'te şunu ara:
 *   "DIAG ROW X" — kaçta durduğunu göreceksin
 *   "DIAG DONE"  — tamamlandıysa sorun başka bir yerde
 */
export const runPrinterDiagnostic = async (deviceId: string): Promise<void> => {
  console.log('=== 🔬 TEŞHİS BAŞLADI ===');

  const BYTES_PER_ROW = 48; // 58mm kağıt için (384px / 8)

  // Tam siyah satır — en basit test verisi
  const blackRow  = new Uint8Array(BYTES_PER_ROW).fill(0xFF);
  // Zebra: siyah-beyaz-siyah-beyaz...
  const zebraRow  = new Uint8Array(BYTES_PER_ROW).fill(0xAA);

  const sendCmd = async (hex: string, delay = 200) => {
    const bytes = hex.match(/.{2}/g)!.map(b => parseInt(b, 16));
    await BleClient.writeWithoutResponse(deviceId, SERVICE_UUID, CMD_CHAR_UUID,
      numbersToDataView(bytes));
    await sleep(delay);
  };

  const sendRow = async (row: Uint8Array, rowIndex: number) => {
    try {
      await BleClient.writeWithoutResponse(deviceId, SERVICE_UUID, DATA_CHAR_UUID,
        numbersToDataView(Array.from(row)));
      console.log(`✓ DIAG ROW ${rowIndex}`);
    } catch (e) {
      console.error(`✗ DIAG ROW ${rowIndex} FAILED:`, e);
      throw e;
    }
  };

  try {
    // Başlat
    await sendCmd('2221A70000000000', 200);
    await sendCmd('2221B10001000000FF', 200);
    await sendCmd('2221A10001000000FF', 200);
    await sendCmd('2221A9000400000230500000', 100); // yoğunluk=80
    console.log('DIAG: Yazıcı hazır');

    // TEST 1: 10 siyah satır — herhangi bir şey çıkıyor mu?
    console.log('--- TEST 1: 10 siyah satır ---');
    for (let i = 0; i < 10; i++) {
      await sendRow(blackRow, i);
      await sleep(20);
    }
    await sleep(500);
    console.log('TEST 1 TAMAM — kağıda baktın mı? Siyah çizgiler çıktı mı?');

    // TEST 2: 50 satır, her satır loglanıyor
    console.log('--- TEST 2: 50 satır ---');
    for (let i = 0; i < 50; i++) {
      const row = i % 2 === 0 ? blackRow : zebraRow;
      await sendRow(row, i);
      await sleep(20);

      // Her 10 satırda bildir
      if (i % 10 === 9) {
        console.log(`DIAG CHECKPOINT: ${i + 1}/50 satır gönderildi`);
        await sleep(100); // kısa nefes
      }
    }
    await sleep(500);
    console.log('TEST 2 TAMAM — 50 satır gönderildi');

    // TEST 3: 100 satır, chunk'sız
    console.log('--- TEST 3: 100 satır (chunk YOK) ---');
    let failedAt = -1;
    for (let i = 0; i < 100; i++) {
      try {
        await sendRow(blackRow, i);
        await sleep(20);
      } catch (e) {
        failedAt = i;
        console.error(`TEST 3 BAŞARISIZ: satır ${i}'de durdu!`);
        break;
      }
    }
    if (failedAt === -1) {
      console.log('TEST 3 TAMAM: 100 satır başarıyla gönderildi');
    } else {
      console.log(`TEST 3 SONUÇ: Satır ${failedAt}'de hata. Yani yazıcı ~${failedAt * 0.125}mm'den sonra duruyor.`);
    }

    await sleep(500);

    // TEST 4: 100 satır, chunk'lı (30+mola)
    console.log('--- TEST 4: 100 satır (CHUNK=30, MOLA=500ms) ---');
    let sentRows = 0;
    const CHUNK = 30;
    while (sentRows < 100) {
      const end = Math.min(sentRows + CHUNK, 100);
      console.log(`DIAG CHUNK: ${sentRows}–${end}`);
      for (let i = sentRows; i < end; i++) {
        await sendRow(blackRow, i);
        await sleep(20);
      }
      sentRows = end;
      if (sentRows < 100) {
        console.log('DIAG CHUNK MOLA 500ms');
        await sleep(500);
      }
    }
    console.log('TEST 4 TAMAM: 100 satır chunk ile gönderildi');

    // Bitir
    await sendCmd('2221AD000100000000', 200);
    await sendCmd('2221A40001000000', 100);

    console.log('=== 🔬 TEŞHİS TAMAMLANDI ===');
    console.log('Logcat çıktısını paylaş — hangi testte durdu?');

  } catch (e) {
    console.error('=== TEŞHİS HATASI ===', e);
    console.log('Hatanın tam mesajını paylaş!');
  }
};

// ─── HIZLI TEST: Sadece N satır gönder ───────────────────────────────────────
export const quickRowTest = async (
  deviceId: string,
  rowCount: number,
  delayMs = 20
): Promise<void> => {
  console.log(`🧪 Hızlı test: ${rowCount} satır, ${delayMs}ms delay`);
  const row = new Uint8Array(48).fill(0xFF);

  for (let i = 0; i < rowCount; i++) {
    try {
      await BleClient.writeWithoutResponse(deviceId, SERVICE_UUID, DATA_CHAR_UUID,
        numbersToDataView(Array.from(row)));
      await sleep(delayMs);
      if (i % 10 === 0) console.log(`QUICK TEST: ${i}/${rowCount}`);
    } catch (e) {
      console.error(`QUICK TEST DURDU: satır ${i}`, e);
      return;
    }
  }
  console.log(`✅ QUICK TEST TAMAMLANDI: ${rowCount} satır`);
};
