import type { DitherMethod } from '@/types';

export function applyDither(
  grayImageData: ImageData,
  method: DitherMethod,
  threshold: number = 128
): ImageData {
  const { width, height, data } = grayImageData;
  const output = new ImageData(width, height);
  const pixels = new Float32Array(data);

  switch (method) {
    case 'none':
      // Dithering yok - sadece threshold uygula
      for (let i = 0; i < pixels.length; i += 4) {
        const val = pixels[i] < threshold ? 0 : 255;
        output.data[i] = val;
        output.data[i + 1] = val;
        output.data[i + 2] = val;
        output.data[i + 3] = 255;
      }
      break;

    case 'threshold':
      for (let i = 0; i < pixels.length; i += 4) {
        const val = pixels[i] < threshold ? 0 : 255;
        output.data[i] = val;
        output.data[i + 1] = val;
        output.data[i + 2] = val;
        output.data[i + 3] = 255;
      }
      break;

    case 'steinberg':
    case 'floyd-steinberg':
      // Floyd-Steinberg dithering
      for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
          const idx = (y * width + x) * 4;
          const oldVal = pixels[idx];
          const newVal = oldVal < threshold ? 0 : 255;
          const error = oldVal - newVal;
          
          output.data[idx] = newVal;
          output.data[idx + 1] = newVal;
          output.data[idx + 2] = newVal;
          output.data[idx + 3] = 255;
          
          // Distribute error: [7/16, 3/16, 5/16, 1/16]
          if (x + 1 < width) pixels[idx + 4] += error * 7 / 16;
          if (x - 1 >= 0 && y + 1 < height) pixels[idx - 4 + width * 4] += error * 3 / 16;
          if (y + 1 < height) pixels[idx + width * 4] += error * 5 / 16;
          if (x + 1 < width && y + 1 < height) pixels[idx + 4 + width * 4] += error * 1 / 16;
        }
      }
      break;

    case 'atkinson':
      // Atkinson dithering
      for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
          const idx = (y * width + x) * 4;
          const oldVal = pixels[idx];
          const newVal = oldVal < threshold ? 0 : 255;
          const error = (oldVal - newVal) / 8;
          
          output.data[idx] = newVal;
          output.data[idx + 1] = newVal;
          output.data[idx + 2] = newVal;
          output.data[idx + 3] = 255;
          
          // Distribute error to 6 neighbors
          const offsets = [
            [1, 0], [2, 0], [-1, 1], [0, 1], [1, 1], [0, 2]
          ];
          for (const [dx, dy] of offsets) {
            const nx = x + dx;
            const ny = y + dy;
            if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
              pixels[(ny * width + nx) * 4] += error;
            }
          }
        }
      }
      break;

    case 'jarvis':
      // Jarvis-Judice-Ninke dithering
      for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
          const idx = (y * width + x) * 4;
          const oldVal = pixels[idx];
          const newVal = oldVal < threshold ? 0 : 255;
          const error = oldVal - newVal;
          
          output.data[idx] = newVal;
          output.data[idx + 1] = newVal;
          output.data[idx + 2] = newVal;
          output.data[idx + 3] = 255;
          
          // Distribute error (48 parts total)
          const offsets = [
            [1, 0, 7], [2, 0, 5],
            [-2, 1, 3], [-1, 1, 5], [0, 1, 7], [1, 1, 5], [2, 1, 3],
            [-2, 2, 1], [-1, 2, 3], [0, 2, 5], [1, 2, 3], [2, 2, 1]
          ];
          for (const [dx, dy, weight] of offsets) {
            const nx = x + dx;
            const ny = y + dy;
            if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
              pixels[(ny * width + nx) * 4] += error * weight / 48;
            }
          }
        }
      }
      break;

    case 'stucki':
      // Stucki dithering
      for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
          const idx = (y * width + x) * 4;
          const oldVal = pixels[idx];
          const newVal = oldVal < threshold ? 0 : 255;
          const error = oldVal - newVal;
          
          output.data[idx] = newVal;
          output.data[idx + 1] = newVal;
          output.data[idx + 2] = newVal;
          output.data[idx + 3] = 255;
          
          // Distribute error (42 parts total)
          const offsets = [
            [1, 0, 8], [2, 0, 4],
            [-2, 1, 2], [-1, 1, 4], [0, 1, 8], [1, 1, 4], [2, 1, 2],
            [-2, 2, 1], [-1, 2, 2], [0, 2, 4], [1, 2, 2], [2, 2, 1]
          ];
          for (const [dx, dy, weight] of offsets) {
            const nx = x + dx;
            const ny = y + dy;
            if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
              pixels[(ny * width + nx) * 4] += error * weight / 42;
            }
          }
        }
      }
      break;

    case 'burkes':
      // Burkes dithering
      for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
          const idx = (y * width + x) * 4;
          const oldVal = pixels[idx];
          const newVal = oldVal < threshold ? 0 : 255;
          const error = oldVal - newVal;
          
          output.data[idx] = newVal;
          output.data[idx + 1] = newVal;
          output.data[idx + 2] = newVal;
          output.data[idx + 3] = 255;
          
          // Distribute error (32 parts total)
          const offsets = [
            [1, 0, 8], [2, 0, 4],
            [-2, 1, 2], [-1, 1, 4], [0, 1, 8], [1, 1, 4], [2, 1, 2]
          ];
          for (const [dx, dy, weight] of offsets) {
            const nx = x + dx;
            const ny = y + dy;
            if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
              pixels[(ny * width + nx) * 4] += error * weight / 32;
            }
          }
        }
      }
      break;

    case 'sierra':
      // Sierra dithering
      for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
          const idx = (y * width + x) * 4;
          const oldVal = pixels[idx];
          const newVal = oldVal < threshold ? 0 : 255;
          const error = oldVal - newVal;
          
          output.data[idx] = newVal;
          output.data[idx + 1] = newVal;
          output.data[idx + 2] = newVal;
          output.data[idx + 3] = 255;
          
          // Distribute error (32 parts total)
          const offsets = [
            [1, 0, 5], [2, 0, 3],
            [-2, 1, 2], [-1, 1, 4], [0, 1, 5], [1, 1, 4], [2, 1, 2],
            [-1, 2, 2], [0, 2, 3], [1, 2, 2]
          ];
          for (const [dx, dy, weight] of offsets) {
            const nx = x + dx;
            const ny = y + dy;
            if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
              pixels[(ny * width + nx) * 4] += error * weight / 32;
            }
          }
        }
      }
      break;

    case 'two-row-sierra':
      // Two-Row Sierra dithering
      for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
          const idx = (y * width + x) * 4;
          const oldVal = pixels[idx];
          const newVal = oldVal < threshold ? 0 : 255;
          const error = oldVal - newVal;
          
          output.data[idx] = newVal;
          output.data[idx + 1] = newVal;
          output.data[idx + 2] = newVal;
          output.data[idx + 3] = 255;
          
          // Distribute error (16 parts total)
          const offsets = [
            [1, 0, 4], [2, 0, 3],
            [-2, 1, 1], [-1, 1, 2], [0, 1, 3], [1, 1, 2], [2, 1, 1]
          ];
          for (const [dx, dy, weight] of offsets) {
            const nx = x + dx;
            const ny = y + dy;
            if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
              pixels[(ny * width + nx) * 4] += error * weight / 16;
            }
          }
        }
      }
      break;

    case 'sierra-lite':
      // Sierra Lite dithering (fastest)
      for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
          const idx = (y * width + x) * 4;
          const oldVal = pixels[idx];
          const newVal = oldVal < threshold ? 0 : 255;
          const error = oldVal - newVal;
          
          output.data[idx] = newVal;
          output.data[idx + 1] = newVal;
          output.data[idx + 2] = newVal;
          output.data[idx + 3] = 255;
          
          // Distribute error (4 parts total)
          const offsets = [
            [1, 0, 2],
            [-1, 1, 1], [0, 1, 1]
          ];
          for (const [dx, dy, weight] of offsets) {
            const nx = x + dx;
            const ny = y + dy;
            if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
              pixels[(ny * width + nx) * 4] += error * weight / 4;
            }
          }
        }
      }
      break;

    case 'bayer4':
    case 'bayer8': {
      const bayer4 = [
        [0, 8, 2, 10],
        [12, 4, 14, 6],
        [3, 11, 1, 9],
        [15, 7, 13, 5]
      ];
      const bayer8 = [
        [0, 32, 8, 40, 2, 34, 10, 42],
        [48, 16, 56, 24, 50, 18, 58, 26],
        [12, 44, 4, 36, 14, 46, 6, 38],
        [60, 28, 52, 20, 62, 30, 54, 22],
        [3, 35, 11, 43, 1, 33, 9, 41],
        [51, 19, 59, 27, 49, 17, 57, 25],
        [15, 47, 7, 39, 13, 45, 5, 37],
        [63, 31, 55, 23, 61, 29, 53, 21]
      ];
      const matrix = method === 'bayer4' ? bayer4 : bayer8;
      const n = matrix.length;
      const scale = 255 / (n * n);
      
      for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
          const idx = (y * width + x) * 4;
          const thresh = (matrix[y % n][x % n] + 0.5) * scale;
          const val = pixels[idx] < thresh ? 0 : 255;
          output.data[idx] = val;
          output.data[idx + 1] = val;
          output.data[idx + 2] = val;
          output.data[idx + 3] = 255;
        }
      }
      break;
    }

    case 'halftone': {
      const dotSize = 4;
      for (let y = 0; y < height; y += dotSize) {
        for (let x = 0; x < width; x += dotSize) {
          let sum = 0;
          let count = 0;
          for (let dy = 0; dy < dotSize && y + dy < height; dy++) {
            for (let dx = 0; dx < dotSize && x + dx < width; dx++) {
              sum += pixels[((y + dy) * width + (x + dx)) * 4];
              count++;
            }
          }
          const avg = sum / count;
          const radius = Math.floor((1 - avg / 255) * (dotSize / 2) * 1.2);
          
          for (let dy = 0; dy < dotSize && y + dy < height; dy++) {
            for (let dx = 0; dx < dotSize && x + dx < width; dx++) {
              const idx = ((y + dy) * width + (x + dx)) * 4;
              const cx = dotSize / 2;
              const cy = dotSize / 2;
              const dist = Math.sqrt((dx - cx) ** 2 + (dy - cy) ** 2);
              const val = dist < radius ? 0 : 255;
              output.data[idx] = val;
              output.data[idx + 1] = val;
              output.data[idx + 2] = val;
              output.data[idx + 3] = 255;
            }
          }
        }
      }
      break;
    }
  }

  return output;
}

export function imageDataToGrayscale(imageData: ImageData): ImageData {
  const { width, height, data } = imageData;
  const output = new ImageData(width, height);
  
  for (let i = 0; i < data.length; i += 4) {
    const gray = 0.299 * data[i] + 0.587 * data[i + 1] + 0.114 * data[i + 2];
    output.data[i] = gray;
    output.data[i + 1] = gray;
    output.data[i + 2] = gray;
    output.data[i + 3] = data[i + 3];
  }
  
  return output;
}

export function applyBrightness(imageData: ImageData, factor: number): ImageData {
  const output = new ImageData(imageData.width, imageData.height);
  for (let i = 0; i < imageData.data.length; i += 4) {
    output.data[i] = Math.min(255, imageData.data[i] * factor);
    output.data[i + 1] = Math.min(255, imageData.data[i + 1] * factor);
    output.data[i + 2] = Math.min(255, imageData.data[i + 2] * factor);
    output.data[i + 3] = imageData.data[i + 3];
  }
  return output;
}

export function applyContrast(imageData: ImageData, factor: number): ImageData {
  const output = new ImageData(imageData.width, imageData.height);
  const intercept = 128 * (1 - factor);
  for (let i = 0; i < imageData.data.length; i += 4) {
    output.data[i] = Math.min(255, Math.max(0, imageData.data[i] * factor + intercept));
    output.data[i + 1] = Math.min(255, Math.max(0, imageData.data[i + 1] * factor + intercept));
    output.data[i + 2] = Math.min(255, Math.max(0, imageData.data[i + 2] * factor + intercept));
    output.data[i + 3] = imageData.data[i + 3];
  }
  return output;
}

export function applyGamma(imageData: ImageData, gamma: number): ImageData {
  const output = new ImageData(imageData.width, imageData.height);
  const invGamma = 1 / gamma;
  for (let i = 0; i < imageData.data.length; i += 4) {
    output.data[i] = Math.pow(imageData.data[i] / 255, invGamma) * 255;
    output.data[i + 1] = Math.pow(imageData.data[i + 1] / 255, invGamma) * 255;
    output.data[i + 2] = Math.pow(imageData.data[i + 2] / 255, invGamma) * 255;
    output.data[i + 3] = imageData.data[i + 3];
  }
  return output;
}

export function applySharpness(imageData: ImageData, factor: number): ImageData {
  if (factor <= 1) return imageData;
  
  const { width, height, data } = imageData;
  const output = new ImageData(width, height);
  const kernel = [
    0, -1, 0,
    -1, 5, -1,
    0, -1, 0
  ];
  
  for (let y = 1; y < height - 1; y++) {
    for (let x = 1; x < width - 1; x++) {
      let r = 0, g = 0, b = 0;
      for (let ky = -1; ky <= 1; ky++) {
        for (let kx = -1; kx <= 1; kx++) {
          const idx = ((y + ky) * width + (x + kx)) * 4;
          const kval = kernel[(ky + 1) * 3 + (kx + 1)];
          r += data[idx] * kval;
          g += data[idx + 1] * kval;
          b += data[idx + 2] * kval;
        }
      }
      const idx = (y * width + x) * 4;
      output.data[idx] = Math.min(255, Math.max(0, r * (factor - 1) + data[idx]));
      output.data[idx + 1] = Math.min(255, Math.max(0, g * (factor - 1) + data[idx + 1]));
      output.data[idx + 2] = Math.min(255, Math.max(0, b * (factor - 1) + data[idx + 2]));
      output.data[idx + 3] = data[idx + 3];
    }
  }
  
  return output;
}

export function invertImage(imageData: ImageData): ImageData {
  const output = new ImageData(imageData.width, imageData.height);
  for (let i = 0; i < imageData.data.length; i += 4) {
    output.data[i] = 255 - imageData.data[i];
    output.data[i + 1] = 255 - imageData.data[i + 1];
    output.data[i + 2] = 255 - imageData.data[i + 2];
    output.data[i + 3] = imageData.data[i + 3];
  }
  return output;
}

export function flipHorizontal(imageData: ImageData): ImageData {
  const { width, height } = imageData;
  const output = new ImageData(width, height);
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const srcIdx = (y * width + x) * 4;
      const dstIdx = (y * width + (width - 1 - x)) * 4;
      output.data[dstIdx] = imageData.data[srcIdx];
      output.data[dstIdx + 1] = imageData.data[srcIdx + 1];
      output.data[dstIdx + 2] = imageData.data[srcIdx + 2];
      output.data[dstIdx + 3] = imageData.data[srcIdx + 3];
    }
  }
  return output;
}

export function flipVertical(imageData: ImageData): ImageData {
  const { width, height } = imageData;
  const output = new ImageData(width, height);
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const srcIdx = (y * width + x) * 4;
      const dstIdx = ((height - 1 - y) * width + x) * 4;
      output.data[dstIdx] = imageData.data[srcIdx];
      output.data[dstIdx + 1] = imageData.data[srcIdx + 1];
      output.data[dstIdx + 2] = imageData.data[srcIdx + 2];
      output.data[dstIdx + 3] = imageData.data[srcIdx + 3];
    }
  }
  return output;
}

export function rotateImage(imageData: ImageData, angle: 0 | 90 | 180 | 270): ImageData {
  if (angle === 0) return imageData;
  
  const { width, height } = imageData;
  const output = angle === 90 || angle === 270 
    ? new ImageData(height, width) 
    : new ImageData(width, height);
  
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const srcIdx = (y * width + x) * 4;
      let dstX = x, dstY = y;
      
      switch (angle) {
        case 90:
          dstX = height - 1 - y;
          dstY = x;
          break;
        case 180:
          dstX = width - 1 - x;
          dstY = height - 1 - y;
          break;
        case 270:
          dstX = y;
          dstY = width - 1 - x;
          break;
      }
      
      const dstIdx = (dstY * output.width + dstX) * 4;
      output.data[dstIdx] = imageData.data[srcIdx];
      output.data[dstIdx + 1] = imageData.data[srcIdx + 1];
      output.data[dstIdx + 2] = imageData.data[srcIdx + 2];
      output.data[dstIdx + 3] = imageData.data[srcIdx + 3];
    }
  }
  
  return output;
}

export function encodeToPrinterFormat(imageData: ImageData, width: number): Uint8Array {
  const height = imageData.height;
  const bytesPerRow = Math.ceil(width / 8);
  const output = new Uint8Array(height * bytesPerRow);
  
  console.log('=== ENCODE TO PRINTER FORMAT ===');
  console.log('Input imageData.width:', imageData.width);
  console.log('Input imageData.height:', imageData.height);
  console.log('Target width:', width);
  console.log('Bytes per row:', bytesPerRow);
  console.log('Output size:', output.length);
  
  let blackPixelCount = 0;
  let totalPixelCount = 0;
  
  for (let y = 0; y < height; y++) {
    for (let byteX = 0; byteX < bytesPerRow; byteX++) {
      let byte = 0;
      for (let bit = 0; bit < 8; bit++) {
        const x = byteX * 8 + bit;
        if (x < width && x < imageData.width) {
          const idx = (y * imageData.width + x) * 4;
          const pixelValue = imageData.data[idx];
          const isBlack = pixelValue < 128;
          
          if (y === 0 && byteX === 0 && bit < 8) {
            console.log(`Pixel [${x},${y}] value: ${pixelValue}, isBlack: ${isBlack}`);
          }
          
          if (isBlack) {
            byte |= (1 << bit);
            blackPixelCount++;
          }
          totalPixelCount++;
        }
      }
      output[y * bytesPerRow + byteX] = byte;
      
      if (y === 0 && byteX < 5) {
        console.log(`Row 0, Byte ${byteX}: 0x${byte.toString(16).padStart(2, '0')} (binary: ${byte.toString(2).padStart(8, '0')})`);
      }
    }
  }
  
  console.log(`Black pixels: ${blackPixelCount}/${totalPixelCount} (${(blackPixelCount/totalPixelCount*100).toFixed(1)}%)`);
  console.log('First 20 output bytes:', Array.from(output.slice(0, 20)).map(b => '0x' + b.toString(16).padStart(2, '0')).join(', '));
  
  return output;
}

export function trimEmptyRows(imageData: Uint8Array, bytesPerRow: number): { data: Uint8Array; rowCount: number; trimmedTop: number } {
  const totalRows = Math.floor(imageData.length / bytesPerRow);
  
  // Find first non-empty row
  let firstNonEmptyRow = 0;
  for (let i = 0; i < totalRows; i++) {
    const rowStart = i * bytesPerRow;
    const rowEnd = rowStart + bytesPerRow;
    const row = imageData.slice(rowStart, rowEnd);
    
    // Check if row has any non-zero bytes
    if (row.some(byte => byte !== 0)) {
      firstNonEmptyRow = i;
      break;
    }
  }
  
  // Find last non-empty row
  let lastNonEmptyRow = totalRows - 1;
  for (let i = totalRows - 1; i >= firstNonEmptyRow; i--) {
    const rowStart = i * bytesPerRow;
    const rowEnd = rowStart + bytesPerRow;
    const row = imageData.slice(rowStart, rowEnd);
    
    // Check if row has any non-zero bytes
    if (row.some(byte => byte !== 0)) {
      lastNonEmptyRow = i;
      break;
    }
  }
  
  // Add small margin (5 rows top, 10 rows bottom)
  const marginTop = 5;
  const marginBottom = 10;
  
  const startRow = Math.max(0, firstNonEmptyRow - marginTop);
  const endRow = Math.min(totalRows - 1, lastNonEmptyRow + marginBottom);
  const newRowCount = endRow - startRow + 1;
  
  // Extract trimmed data
  const trimmedData = imageData.slice(startRow * bytesPerRow, (endRow + 1) * bytesPerRow);
  
  console.log(`Trimmed rows: ${firstNonEmptyRow} to ${lastNonEmptyRow} (${totalRows} -> ${newRowCount} rows, trimmed ${firstNonEmptyRow - marginTop} from top)`);
  
  return {
    data: trimmedData,
    rowCount: newRowCount,
    trimmedTop: firstNonEmptyRow - marginTop
  };
}
