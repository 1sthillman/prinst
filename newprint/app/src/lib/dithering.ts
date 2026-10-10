// ============================================
// MXW01 Print Pro - Dithering Algoritmaları
// ============================================

/**
 * Floyd-Steinberg dithering algoritması
 */
export const applyFloydSteinberg = (
  imageData: ImageData,
  threshold: number = 128
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const width = imageData.width;
  const height = imageData.height;

  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const idx = (y * width + x) * 4;
      const oldPixel = data[idx];
      const newPixel = oldPixel < threshold ? 0 : 255;
      const error = oldPixel - newPixel;

      data[idx] = data[idx + 1] = data[idx + 2] = newPixel;

      if (x + 1 < width) {
        data[idx + 4] += (error * 7) / 16;
      }
      if (x - 1 >= 0 && y + 1 < height) {
        data[idx - 4 + width * 4] += (error * 3) / 16;
      }
      if (y + 1 < height) {
        data[idx + width * 4] += (error * 5) / 16;
      }
      if (x + 1 < width && y + 1 < height) {
        data[idx + 4 + width * 4] += (error * 1) / 16;
      }
    }
  }

  return new ImageData(data, width, height);
};

/**
 * Atkinson dithering algoritması
 */
export const applyAtkinson = (
  imageData: ImageData,
  threshold: number = 128
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const width = imageData.width;
  const height = imageData.height;

  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const idx = (y * width + x) * 4;
      const oldPixel = data[idx];
      const newPixel = oldPixel < threshold ? 0 : 255;
      const error = Math.floor((oldPixel - newPixel) / 8);

      data[idx] = data[idx + 1] = data[idx + 2] = newPixel;

      const offsets = [
        [1, 0], [2, 0],
        [-1, 1], [0, 1], [1, 1],
        [0, 2]
      ];

      for (const [dx, dy] of offsets) {
        const nx = x + (dx as number);
        const ny = y + (dy as number);
        if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
          const nIdx = (ny * width + nx) * 4;
          data[nIdx] += error;
        }
      }
    }
  }

  return new ImageData(data, width, height);
};

/**
 * Steinberg dithering algoritması (Geliştirilmiş)
 */
export const applySteinberg = (
  imageData: ImageData,
  threshold: number = 128
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const width = imageData.width;
  const height = imageData.height;

  const matrix = [
    [0, 0, 0, 8, 4],
    [2, 4, 8, 4, 2],
    [1, 2, 4, 2, 1]
  ];
  const divisor = 42;

  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const idx = (y * width + x) * 4;
      const oldPixel = data[idx];
      const newPixel = oldPixel < threshold ? 0 : 255;
      const error = oldPixel - newPixel;

      data[idx] = data[idx + 1] = data[idx + 2] = newPixel;

      for (let my = 0; my < 3; my++) {
        for (let mx = 0; mx < 5; mx++) {
          const ny = y + my;
          const nx = x + mx - 2;
          if (nx >= 0 && nx < width && ny >= 0 && ny < height && matrix[my][mx] > 0) {
            const nIdx = (ny * width + nx) * 4;
            data[nIdx] += (error * matrix[my][mx]) / divisor;
          }
        }
      }
    }
  }

  return new ImageData(data, width, height);
};

/**
 * Grayscale dönüşümü
 */
export const imageDataToGrayscale = (imageData: ImageData): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);

  for (let i = 0; i < data.length; i += 4) {
    const r = data[i];
    const g = data[i + 1];
    const b = data[i + 2];
    const gray = 0.299 * r + 0.587 * g + 0.114 * b;
    data[i] = data[i + 1] = data[i + 2] = gray;
  }

  return new ImageData(data, imageData.width, imageData.height);
};

/**
 * Grayscale dönüşümü (alias)
 */
export const applyGrayscale = (imageData: ImageData): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);

  for (let i = 0; i < data.length; i += 4) {
    const r = data[i];
    const g = data[i + 1];
    const b = data[i + 2];
    const gray = 0.299 * r + 0.587 * g + 0.114 * b;
    data[i] = data[i + 1] = data[i + 2] = gray;
  }

  return new ImageData(data, imageData.width, imageData.height);
};

/**
 * Parlaklık ayarı
 */
export const applyBrightness = (
  imageData: ImageData,
  factor: number
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const multiplier = factor / 100;

  for (let i = 0; i < data.length; i += 4) {
    data[i] = Math.min(255, data[i] * multiplier);
    data[i + 1] = Math.min(255, data[i + 1] * multiplier);
    data[i + 2] = Math.min(255, data[i + 2] * multiplier);
  }

  return new ImageData(data, imageData.width, imageData.height);
};

/**
 * Kontrast ayarı
 */
export const applyContrast = (
  imageData: ImageData,
  factor: number
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const multiplier = factor / 100;

  for (let i = 0; i < data.length; i += 4) {
    data[i] = Math.min(255, Math.max(0, ((data[i] - 128) * multiplier) + 128));
    data[i + 1] = Math.min(255, Math.max(0, ((data[i + 1] - 128) * multiplier) + 128));
    data[i + 2] = Math.min(255, Math.max(0, ((data[i + 2] - 128) * multiplier) + 128));
  }

  return new ImageData(data, imageData.width, imageData.height);
};

/**
 * Gamma düzeltmesi
 */
export const applyGamma = (
  imageData: ImageData,
  gamma: number
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const gammaCorrection = 1 / (gamma / 100);

  for (let i = 0; i < data.length; i += 4) {
    data[i] = Math.min(255, 255 * Math.pow(data[i] / 255, gammaCorrection));
    data[i + 1] = Math.min(255, 255 * Math.pow(data[i + 1] / 255, gammaCorrection));
    data[i + 2] = Math.min(255, 255 * Math.pow(data[i + 2] / 255, gammaCorrection));
  }

  return new ImageData(data, imageData.width, imageData.height);
};

/**
 * Keskinlik ayarı
 */
export const applySharpness = (
  imageData: ImageData,
  factor: number
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const width = imageData.width;
  const height = imageData.height;
  const output = new Uint8ClampedArray(data);

  const kernel = [
    [0, -1, 0],
    [-1, 5, -1],
    [0, -1, 0]
  ];

  const strength = factor / 100;

  for (let y = 1; y < height - 1; y++) {
    for (let x = 1; x < width - 1; x++) {
      const idx = (y * width + x) * 4;

      for (let c = 0; c < 3; c++) {
        let sum = 0;
        for (let ky = -1; ky <= 1; ky++) {
          for (let kx = -1; kx <= 1; kx++) {
            const nIdx = ((y + ky) * width + (x + kx)) * 4;
            sum += data[nIdx + c] * kernel[ky + 1][kx + 1];
          }
        }
        output[idx + c] = Math.min(255, Math.max(0, data[idx + c] + (sum - data[idx + c]) * strength));
      }
    }
  }

  return new ImageData(output, width, height);
};

/**
 * Bulanıklık efekti
 */
export const applyBlur = (
  imageData: ImageData,
  radius: number
): ImageData => {
  if (radius <= 0) return imageData;

  const data = new Uint8ClampedArray(imageData.data);
  const width = imageData.width;
  const height = imageData.height;
  const output = new Uint8ClampedArray(data.length);

  const size = Math.ceil(radius);
  const kernel: number[] = [];
  let sum = 0;

  for (let i = -size; i <= size; i++) {
    const value = Math.exp(-(i * i) / (2 * radius * radius));
    kernel.push(value);
    sum += value;
  }

  for (let i = 0; i < kernel.length; i++) {
    kernel[i] /= sum;
  }

  // Yatal geçiş
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      for (let c = 0; c < 3; c++) {
        let val = 0;
        for (let k = -size; k <= size; k++) {
          const px = Math.min(width - 1, Math.max(0, x + k));
          val += data[(y * width + px) * 4 + c] * kernel[k + size];
        }
        output[(y * width + x) * 4 + c] = val;
      }
      output[(y * width + x) * 4 + 3] = 255;
    }
  }

  // Dikey geçiş
  const temp = new Uint8ClampedArray(output);
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      for (let c = 0; c < 3; c++) {
        let val = 0;
        for (let k = -size; k <= size; k++) {
          const py = Math.min(height - 1, Math.max(0, y + k));
          val += temp[(py * width + x) * 4 + c] * kernel[k + size];
        }
        output[(y * width + x) * 4 + c] = val;
      }
    }
  }

  return new ImageData(output, width, height);
};

/**
 * Yatay çevirme
 */
export const applyFlipH = (imageData: ImageData): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const width = imageData.width;
  const height = imageData.height;
  const output = new Uint8ClampedArray(data.length);

  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const srcIdx = (y * width + x) * 4;
      const dstIdx = (y * width + (width - 1 - x)) * 4;
      output[dstIdx] = data[srcIdx];
      output[dstIdx + 1] = data[srcIdx + 1];
      output[dstIdx + 2] = data[srcIdx + 2];
      output[dstIdx + 3] = data[srcIdx + 3];
    }
  }

  return new ImageData(output, width, height);
};

/**
 * Dikey çevirme
 */
export const applyFlipV = (imageData: ImageData): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const width = imageData.width;
  const height = imageData.height;
  const output = new Uint8ClampedArray(data.length);

  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const srcIdx = (y * width + x) * 4;
      const dstIdx = ((height - 1 - y) * width + x) * 4;
      output[dstIdx] = data[srcIdx];
      output[dstIdx + 1] = data[srcIdx + 1];
      output[dstIdx + 2] = data[srcIdx + 2];
      output[dstIdx + 3] = data[srcIdx + 3];
    }
  }

  return new ImageData(output, width, height);
};

/**
 * Renkleri ters çevirme
 */
export const applyInvert = (imageData: ImageData): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);

  for (let i = 0; i < data.length; i += 4) {
    data[i] = 255 - data[i];
    data[i + 1] = 255 - data[i + 1];
    data[i + 2] = 255 - data[i + 2];
  }

  return new ImageData(data, imageData.width, imageData.height);
};

/**
 * Sepia efekti
 */
export const applySepia = (imageData: ImageData): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);

  for (let i = 0; i < data.length; i += 4) {
    const r = data[i];
    const g = data[i + 1];
    const b = data[i + 2];

    data[i] = Math.min(255, (r * 0.393) + (g * 0.769) + (b * 0.189));
    data[i + 1] = Math.min(255, (r * 0.349) + (g * 0.686) + (b * 0.168));
    data[i + 2] = Math.min(255, (r * 0.272) + (g * 0.534) + (b * 0.131));
  }

  return new ImageData(data, imageData.width, imageData.height);
};

/**
 * Hue döndürme
 */
export const applyHueRotate = (
  imageData: ImageData,
  degrees: number
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);

  for (let i = 0; i < data.length; i += 4) {
    const r = data[i] / 255;
    const g = data[i + 1] / 255;
    const b = data[i + 2] / 255;

    const max = Math.max(r, g, b);
    const min = Math.min(r, g, b);
    const delta = max - min;

    let h = 0;
    let s = max === 0 ? 0 : delta / max;
    let v = max;

    if (delta !== 0) {
      if (max === r) h = ((g - b) / delta) % 6;
      else if (max === g) h = (b - r) / delta + 2;
      else h = (r - g) / delta + 4;
    }

    h = (h * 60 + degrees) % 360;
    if (h < 0) h += 360;

    const c = v * s;
    const x = c * (1 - Math.abs((h / 60) % 2 - 1));
    const m = v - c;

    let [r1, g1, b1] = [0, 0, 0];

    if (h < 60) [r1, g1, b1] = [c, x, 0];
    else if (h < 120) [r1, g1, b1] = [x, c, 0];
    else if (h < 180) [r1, g1, b1] = [0, c, x];
    else if (h < 240) [r1, g1, b1] = [0, x, c];
    else if (h < 300) [r1, g1, b1] = [x, 0, c];
    else [r1, g1, b1] = [c, 0, x];

    data[i] = (r1 + m) * 255;
    data[i + 1] = (g1 + m) * 255;
    data[i + 2] = (b1 + m) * 255;
  }

  return new ImageData(data, imageData.width, imageData.height);
};

/**
 * Doygunluk ayarı
 */
export const applySaturation = (
  imageData: ImageData,
  factor: number
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const multiplier = factor / 100;

  for (let i = 0; i < data.length; i += 4) {
    const r = data[i];
    const g = data[i + 1];
    const b = data[i + 2];

    const gray = 0.299 * r + 0.587 * g + 0.114 * b;

    data[i] = Math.min(255, Math.max(0, gray + (r - gray) * multiplier));
    data[i + 1] = Math.min(255, Math.max(0, gray + (g - gray) * multiplier));
    data[i + 2] = Math.min(255, Math.max(0, gray + (b - gray) * multiplier));
  }

  return new ImageData(data, imageData.width, imageData.height);
};

/**
 * Eşik değeri uygulama
 */
export const applyThreshold = (
  imageData: ImageData,
  threshold: number
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);

  for (let i = 0; i < data.length; i += 4) {
    const gray = 0.299 * data[i] + 0.587 * data[i + 1] + 0.114 * data[i + 2];
    const value = gray < threshold ? 0 : 255;
    data[i] = data[i + 1] = data[i + 2] = value;
  }

  return new ImageData(data, imageData.width, imageData.height);
};

/**
 * Dithering uygula
 */
export const applyDithering = (
  imageData: ImageData,
  algorithm: 'steinberg' | 'atkinson' | 'floyd' | 'none',
  threshold: number = 128
): ImageData => {
  if (algorithm === 'none') {
    return applyThreshold(imageData, threshold);
  }

  switch (algorithm) {
    case 'atkinson':
      return applyAtkinson(imageData, threshold);
    case 'floyd':
      return applyFloydSteinberg(imageData, threshold);
    case 'steinberg':
    default:
      return applySteinberg(imageData, threshold);
  }
};

/**
 * Tüm efektleri uygula
 */
export const applyAllEffects = (
  imageData: ImageData,
  effects: {
    brightness?: number;
    contrast?: number;
    saturation?: number;
    gamma?: number;
    sharpness?: number;
    blur?: number;
    threshold?: number;
    invert?: boolean;
    grayscale?: boolean;
    sepia?: boolean;
    hueRotate?: number;
  }
): ImageData => {
  let result = new ImageData(
    new Uint8ClampedArray(imageData.data),
    imageData.width,
    imageData.height
  );

  if (effects.brightness !== undefined && effects.brightness !== 100) {
    result = applyBrightness(result, effects.brightness);
  }
  if (effects.contrast !== undefined && effects.contrast !== 100) {
    result = applyContrast(result, effects.contrast);
  }
  if (effects.saturation !== undefined && effects.saturation !== 100) {
    result = applySaturation(result, effects.saturation);
  }
  if (effects.gamma !== undefined && effects.gamma !== 100) {
    result = applyGamma(result, effects.gamma);
  }
  if (effects.hueRotate !== undefined && effects.hueRotate !== 0) {
    result = applyHueRotate(result, effects.hueRotate);
  }
  if (effects.sepia) {
    result = applySepia(result);
  }
  if (effects.grayscale) {
    result = imageDataToGrayscale(result);
  }
  if (effects.blur !== undefined && effects.blur > 0) {
    result = applyBlur(result, effects.blur);
  }
  if (effects.sharpness !== undefined && effects.sharpness > 0) {
    result = applySharpness(result, effects.sharpness);
  }
  if (effects.invert) {
    result = applyInvert(result);
  }

  return result;
};

/**
 * Yazıcı formatına dönüştür
 */
export const encodeToPrinterFormat = (
  imageData: ImageData,
  width: number
): Uint8Array => {
  const bytesPerRow = Math.ceil(width / 8);
  const height = imageData.height;
  const output = new Uint8Array(height * bytesPerRow);

  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const pixelIndex = (y * width + x) * 4;
      const isBlack = imageData.data[pixelIndex] < 128;

      if (isBlack) {
        const byteIndex = y * bytesPerRow + Math.floor(x / 8);
        const bitIndex = 7 - (x % 8);
        output[byteIndex] |= 1 << bitIndex;
      }
    }
  }

  return output;
};

/**
 * Görüntüyü döndür
 */
export const rotateImage = (
  imageData: ImageData,
  angle: 0 | 90 | 180 | 270
): ImageData => {
  if (angle === 0) return imageData;

  const width = imageData.width;
  const height = imageData.height;
  const data = imageData.data;

  let newWidth = width;
  let newHeight = height;

  if (angle === 90 || angle === 270) {
    newWidth = height;
    newHeight = width;
  }

  const output = new Uint8ClampedArray(newWidth * newHeight * 4);

  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      let newX = x;
      let newY = y;

      if (angle === 90) {
        newX = height - 1 - y;
        newY = x;
      } else if (angle === 180) {
        newX = width - 1 - x;
        newY = height - 1 - y;
      } else if (angle === 270) {
        newX = y;
        newY = width - 1 - x;
      }

      const srcIdx = (y * width + x) * 4;
      const dstIdx = (newY * newWidth + newX) * 4;

      output[dstIdx] = data[srcIdx];
      output[dstIdx + 1] = data[srcIdx + 1];
      output[dstIdx + 2] = data[srcIdx + 2];
      output[dstIdx + 3] = data[srcIdx + 3];
    }
  }

  return new ImageData(output, newWidth, newHeight);
};

/**
 * Görüntüyü kırp
 */
export const cropImage = (
  imageData: ImageData,
  crop: { x: number; y: number; width: number; height: number }
): ImageData => {
  const srcWidth = imageData.width;
  const srcHeight = imageData.height;
  const data = imageData.data;

  const x = Math.max(0, Math.min(crop.x, srcWidth - 1));
  const y = Math.max(0, Math.min(crop.y, srcHeight - 1));
  const width = Math.min(crop.width, srcWidth - x);
  const height = Math.min(crop.height, srcHeight - y);

  const output = new Uint8ClampedArray(width * height * 4);

  for (let row = 0; row < height; row++) {
    for (let col = 0; col < width; col++) {
      const srcIdx = ((y + row) * srcWidth + (x + col)) * 4;
      const dstIdx = (row * width + col) * 4;

      output[dstIdx] = data[srcIdx];
      output[dstIdx + 1] = data[srcIdx + 1];
      output[dstIdx + 2] = data[srcIdx + 2];
      output[dstIdx + 3] = data[srcIdx + 3];
    }
  }

  return new ImageData(output, width, height);
};

/**
 * Görüntüyü yeniden boyutlandır
 */
export const resizeImage = (
  imageData: ImageData,
  newWidth: number,
  newHeight: number
): ImageData => {
  const srcWidth = imageData.width;
  const srcHeight = imageData.height;
  const srcData = imageData.data;

  const output = new Uint8ClampedArray(newWidth * newHeight * 4);

  const xRatio = srcWidth / newWidth;
  const yRatio = srcHeight / newHeight;

  for (let y = 0; y < newHeight; y++) {
    for (let x = 0; x < newWidth; x++) {
      const srcX = Math.floor(x * xRatio);
      const srcY = Math.floor(y * yRatio);

      const srcIdx = (srcY * srcWidth + srcX) * 4;
      const dstIdx = (y * newWidth + x) * 4;

      output[dstIdx] = srcData[srcIdx];
      output[dstIdx + 1] = srcData[srcIdx + 1];
      output[dstIdx + 2] = srcData[srcIdx + 2];
      output[dstIdx + 3] = srcData[srcIdx + 3];
    }
  }

  return new ImageData(output, newWidth, newHeight);
};
