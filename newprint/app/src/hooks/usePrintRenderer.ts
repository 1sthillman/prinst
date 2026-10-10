// @ts-nocheck
import { useCallback, useRef } from 'react';
import type { PrintJob } from '@/types';

export type PaperWidth = 58 | 80;

import {
  applyDither,
  imageDataToGrayscale,
  applyBrightness,
  applyContrast,
  applyGamma,
  applySharpness,
  invertImage,
  flipHorizontal,
  flipVertical,
  encodeToPrinterFormat
} from '@/utils/dithering';

const PAPER_WIDTHS: Record<PaperWidth, number> = { 58: 384, 80: 576 };

export function usePrintRenderer() {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  const getTextWidth = useCallback((text: string, font: string): number => {
    const canvas = document.createElement('canvas');
    const ctx = canvas.getContext('2d');
    if (!ctx) return 0;
    ctx.font = font;
    return ctx.measureText(text).width;
  }, []);

  const wrapText = useCallback((text: string, font: string, maxWidth: number): string[] => {
    const words = text.split(' ');
    const lines: string[] = [];
    let currentLine = '';

    for (const word of words) {
      const testLine = currentLine ? `${currentLine} ${word}` : word;
      const width = getTextWidth(testLine, font);
      
      if (width <= maxWidth - 16) {
        currentLine = testLine;
      } else {
        if (currentLine) lines.push(currentLine);
        currentLine = word;
      }
    }
    if (currentLine) lines.push(currentLine);
    
    return lines.length ? lines : [text];
  }, [getTextWidth]);

  const findMaxFontSize = useCallback((text: string, maxWidth: number, bold: boolean): number => {
    for (let size = 160; size >= 8; size -= 2) {
      const font = `${bold ? 'bold' : 'normal'} ${size}px system-ui, -apple-system, sans-serif`;
      if (getTextWidth(text, font) <= maxWidth - 16) {
        return size;
      }
    }
    return 8;
  }, [getTextWidth]);

  const renderTextJob = useCallback((ctx: CanvasRenderingContext2D, job: any, width: number): number => {
    const text = job.text || '';
    const bold = job.bold || false;
    const italic = job.italic || false;
    const align = job.align || 'left';
    const lineSpacing = job.lineSpacing || 4;
    const fontSize = job.fontSize === 'auto' 
      ? findMaxFontSize(text, width, bold)
      : (job.fontSize || 24);
    
    console.log(`renderTextJob: text="${text}", fontSize=${fontSize}, bold=${bold}`);
    
    const fontStyle = `${bold ? 'bold' : ''} ${italic ? 'italic' : ''} ${fontSize}px system-ui, -apple-system, sans-serif`;
    ctx.font = fontStyle.trim();
    
    console.log(`Font style: "${ctx.font}"`);
    
    const lines = wrapText(text, ctx.font, width);
    console.log(`Lines: ${lines.length}`, lines);
    
    const lineHeight = (fontSize as number) * 1.2;
    const totalHeight = (lines.length * lineHeight) + ((lines.length - 1) * lineSpacing);
    
    console.log(`Total height: ${totalHeight}, lineHeight: ${lineHeight}`);
    
    ctx.fillStyle = job.background || 'white';
    ctx.fillRect(0, 0, width, totalHeight + (job.marginTop || 0) + (job.marginBottom || 0));
    
    ctx.fillStyle = job.textColor || 'black';
    console.log(`Fill style for text: ${ctx.fillStyle}`);
    
    let y = (job.marginTop || 0) + lineHeight;
    
    for (const line of lines) {
      const textWidth = ctx.measureText(line).width;
      let x = 8;
      
      if (align === 'center') {
        x = (width - textWidth) / 2;
      } else if (align === 'right') {
        x = width - textWidth - 8;
      }
      
      console.log(`Drawing text "${line}" at (${x}, ${y})`);
      ctx.fillText(line, x, y);
      y += lineHeight + lineSpacing;
    }
    
    return totalHeight + (job.marginTop || 0) + (job.marginBottom || 0);
  }, [wrapText, findMaxFontSize]);

  const renderSeparatorJob = useCallback((ctx: CanvasRenderingContext2D, job: any, width: number): number => {
    const style = job.style || 'solid';
    const marginTop = job.marginTop || 6;
    const marginBottom = job.marginBottom || 6;
    const height = marginTop + 6 + marginBottom;
    const y = marginTop + 3;
    
    ctx.fillStyle = 'white';
    ctx.fillRect(0, 0, width, height);
    
    ctx.strokeStyle = 'black';
    ctx.lineWidth = style === 'thick' ? 4 : 2;
    ctx.lineCap = 'round';
    
    if (style === 'solid' || style === 'thick') {
      ctx.beginPath();
      ctx.moveTo(8, y);
      ctx.lineTo(width - 8, y);
      ctx.stroke();
    } else if (style === 'dashed') {
      ctx.setLineDash([12, 6]);
      ctx.beginPath();
      ctx.moveTo(8, y);
      ctx.lineTo(width - 8, y);
      ctx.stroke();
      ctx.setLineDash([]);
    } else if (style === 'double') {
      ctx.lineWidth = 1;
      ctx.beginPath();
      ctx.moveTo(8, y - 2);
      ctx.lineTo(width - 8, y - 2);
      ctx.stroke();
      ctx.beginPath();
      ctx.moveTo(8, y + 2);
      ctx.lineTo(width - 8, y + 2);
      ctx.stroke();
    } else if (style === 'dotted') {
      for (let x = 8; x < width - 8; x += 8) {
        ctx.beginPath();
        ctx.arc(x, y, 1.5, 0, Math.PI * 2);
        ctx.fillStyle = 'black';
        ctx.fill();
      }
    }
    
    return height;
  }, []);

  const renderImageJob = useCallback(async (ctx: CanvasRenderingContext2D, job: any, width: number): Promise<number> => {
    console.log('🖼️ renderImageJob called with job:', {
      hasImageData: !!job.imageData,
      hasContentImageData: !!job.content?.imageData,
      imageDataLength: (job.imageData || job.content?.imageData)?.length,
      imageDataStart: (job.imageData || job.content?.imageData)?.substring(0, 50),
      jobKeys: Object.keys(job)
    });
    
    // İmage data'yı bul - hem direkt hem de content içinde olabilir
    const imageData = job.imageData || job.content?.imageData;
    const marginTop = job.marginTop || job.content?.marginTop || 8;
    const marginBottom = job.marginBottom || job.content?.marginBottom || 8;
    const rotate = job.rotate || job.content?.rotate || 0;
    const crop = job.crop || job.content?.crop;
    const brightness = job.brightness || job.content?.brightness || 1;
    const contrast = job.contrast || job.content?.contrast || 1;
    const gamma = job.gamma || job.content?.gamma || 1;
    const sharpness = job.sharpness || job.content?.sharpness || 1;
    const flipH = job.flipH || job.content?.flipH || false;
    const flipV = job.flipV || job.content?.flipV || false;
    const invert = job.invert || job.content?.invert || false;
    const dither = job.dither || job.content?.dither || 'steinberg';
    const threshold = job.threshold || job.content?.threshold || 128;
    const orientation = job.orientation || job.content?.orientation;
    
    if (!imageData) {
      console.error('❌ NO IMAGE DATA IN JOB!');
      ctx.fillStyle = 'white';
      ctx.fillRect(0, 0, width, 60);
      ctx.fillStyle = 'black';
      ctx.font = '16px system-ui';
      ctx.fillText('Görsel yüklenmedi', 10, 35);
      return 60;
    }

    console.log('✅ Image data found, creating Image element...');

    return new Promise((resolve) => {
      const img = new Image();
      img.onload = () => {
        const tempCanvas = document.createElement('canvas');
        const tempCtx = tempCanvas.getContext('2d');
        if (!tempCtx) return;

        // Calculate source dimensions (with crop if defined)
        let sx = 0, sy = 0, sw = img.width, sh = img.height;
        if (crop) {
          sx = (crop.x / 100) * img.width;
          sy = (crop.y / 100) * img.height;
          sw = (crop.width / 100) * img.width;
          sh = (crop.height / 100) * img.height;
        }

        // CRITICAL FIX: Calculate dimensions to maintain aspect ratio
        // The image should ALWAYS fit within paper width and maintain its aspect ratio
        let sourceAspect = sw / sh;
        
        // If we're rotating 90 or 270, we need to swap the aspect ratio
        if (rotate === 90 || rotate === 270) {
          sourceAspect = sh / sw; // Swap aspect ratio
        }

        // Calculate target dimensions - ALWAYS maintain aspect ratio
        let finalWidth = width;
        let finalHeight: number;
        
        // ALWAYS maintain aspect ratio - ignore orientation parameter
        // The image should be scaled to fit paper width while maintaining its natural proportions
        finalHeight = Math.round(finalWidth / sourceAspect);
        
        console.log(`📐 Image dimensions: source=${sw}x${sh}, aspect=${sourceAspect.toFixed(2)}, final=${finalWidth}x${finalHeight}`);

        // For 90/270 rotation: draw on a canvas with original orientation, then rotate
        if (rotate === 90 || rotate === 270) {
          // Step 1: Draw image in original orientation
          const preRotateCanvas = document.createElement('canvas');
          const preRotateCtx = preRotateCanvas.getContext('2d');
          if (!preRotateCtx) return;
          
          // Before rotation, dimensions are swapped
          preRotateCanvas.width = finalHeight;
          preRotateCanvas.height = finalWidth;
          
          preRotateCtx.fillStyle = 'white';
          preRotateCtx.fillRect(0, 0, preRotateCanvas.width, preRotateCanvas.height);
          preRotateCtx.drawImage(img, sx, sy, sw, sh, 0, 0, preRotateCanvas.width, preRotateCanvas.height);
          
          // Step 2: Create final canvas with rotated dimensions
          tempCanvas.width = finalWidth;
          tempCanvas.height = finalHeight;
          
          tempCtx.fillStyle = 'white';
          tempCtx.fillRect(0, 0, tempCanvas.width, tempCanvas.height);
          
          // Step 3: Rotate and draw
          tempCtx.save();
          tempCtx.translate(tempCanvas.width / 2, tempCanvas.height / 2);
          tempCtx.rotate((rotate * Math.PI) / 180);
          tempCtx.drawImage(preRotateCanvas, -preRotateCanvas.width / 2, -preRotateCanvas.height / 2);
          tempCtx.restore();
        } else {
          // No rotation or 180 degree rotation
          tempCanvas.width = finalWidth;
          tempCanvas.height = finalHeight;
          
          tempCtx.fillStyle = 'white';
          tempCtx.fillRect(0, 0, tempCanvas.width, tempCanvas.height);
          
          if (rotate === 180) {
            tempCtx.save();
            tempCtx.translate(tempCanvas.width / 2, tempCanvas.height / 2);
            tempCtx.rotate(Math.PI);
            tempCtx.drawImage(img, sx, sy, sw, sh, -tempCanvas.width / 2, -tempCanvas.height / 2, tempCanvas.width, tempCanvas.height);
            tempCtx.restore();
          } else {
            tempCtx.drawImage(img, sx, sy, sw, sh, 0, 0, tempCanvas.width, tempCanvas.height);
          }
        }
        
        let imageData = tempCtx.getImageData(0, 0, tempCanvas.width, tempCanvas.height);
        
        // Apply adjustments
        if (brightness !== undefined && brightness !== 1) {
          imageData = applyBrightness(imageData, brightness);
        }
        if (contrast !== undefined && contrast !== 1) {
          imageData = applyContrast(imageData, contrast);
        }
        if (gamma !== undefined && gamma !== 1) {
          imageData = applyGamma(imageData, gamma);
        }
        if (sharpness !== undefined && sharpness !== 1) {
          imageData = applySharpness(imageData, sharpness);
        }
        if (flipH) {
          imageData = flipHorizontal(imageData);
        }
        if (flipV) {
          imageData = flipVertical(imageData);
        }

        // Convert to grayscale and dither
        let grayData = imageDataToGrayscale(imageData);
        if (invert) {
          grayData = invertImage(grayData);
        }
        
        const dithered = applyDither(grayData, dither || 'steinberg', threshold || 128);
        
        // CRITICAL FIX: ctx.putImageData ignores transforms (translate)!
        // We need to use drawImage instead to respect ctx.translate(0, y)
        const finalCanvasHeight = tempCanvas.height + marginTop + marginBottom;
        
        // Fill background with white
        ctx.fillStyle = 'white';
        ctx.fillRect(0, 0, width, finalCanvasHeight);
        
        // Create a temporary canvas for the dithered image
        const ditheredCanvas = document.createElement('canvas');
        ditheredCanvas.width = dithered.width;
        ditheredCanvas.height = dithered.height;
        const ditheredCtx = ditheredCanvas.getContext('2d');
        if (ditheredCtx) {
          ditheredCtx.putImageData(dithered, 0, 0);
          // Now use drawImage which RESPECTS transforms
          ctx.drawImage(ditheredCanvas, 0, marginTop);
        }
        
        console.log(`✅ Image rendered: ${tempCanvas.width}x${tempCanvas.height}, total height with margins: ${finalCanvasHeight}`);
        
        resolve(finalCanvasHeight);
      };
      img.onerror = () => {
        console.error('❌ Image load error');
        ctx.fillStyle = 'white';
        ctx.fillRect(0, 0, width, 60);
        ctx.fillStyle = 'black';
        ctx.font = '16px system-ui';
        ctx.fillText('Görsel yüklenemedi', 10, 35);
        resolve(60);
      };
      img.src = imageData || '';
    });
  }, []);

  const renderQRJob = useCallback(async (ctx: CanvasRenderingContext2D, job: any, width: number): Promise<number> => {
    const data = job.data || 'https://example.com';
    const size = job.size || Math.min(200, width - 40);
    const align = job.align || 'center';
    const marginTop = job.marginTop || 8;
    const marginBottom = job.marginBottom || 8;
    const label = job.label;

    return new Promise((resolve) => {
      import('qrcode').then((QRCode) => {
        const canvas = document.createElement('canvas');
        QRCode.toCanvas(canvas, data, { 
          width: size, 
          margin: 2,
          color: { dark: '#000000', light: '#ffffff' }
        }, (err: Error | null | undefined) => {
          if (err) {
            ctx.fillStyle = 'white';
            ctx.fillRect(0, 0, width, 60);
            ctx.fillStyle = 'black';
            ctx.fillText('QR hatası', 10, 35);
            resolve(60);
            return;
          }

          const labelHeight = label ? 30 : 0;
          const totalHeight = size + marginTop + marginBottom + labelHeight;
          
          ctx.fillStyle = 'white';
          ctx.fillRect(0, 0, width, totalHeight);

          let x = 20;
          if (align === 'center') x = (width - size) / 2;
          if (align === 'right') x = width - size - 20;

          ctx.drawImage(canvas, x, marginTop);

          if (label) {
            ctx.fillStyle = 'black';
            ctx.font = '16px system-ui';
            const labelWidth = ctx.measureText(label).width;
            let labelX = x;
            if (align === 'center') labelX = (width - labelWidth) / 2;
            ctx.fillText(label, labelX, marginTop + size + 20);
          }

          resolve(totalHeight);
        });
      });
    });
  }, []);

  const renderBarcodeJob = useCallback(async (ctx: CanvasRenderingContext2D, job: any, width: number): Promise<number> => {
    const data = job.data || '123456789';
    const format = job.format || 'code128';
    const height = job.height || 60;
    const showText = job.showText !== false;
    const align = job.align || 'center';
    const marginTop = job.marginTop || 8;
    const marginBottom = job.marginBottom || 8;

    return new Promise((resolve) => {
      import('jsbarcode').then((JsBarcodeModule) => {
        const JsBarcode = JsBarcodeModule.default;
        const canvas = document.createElement('canvas');
        try {
          JsBarcode(canvas, data, {
            format: format.toUpperCase(),
            height: height,
            displayValue: showText,
            margin: 0,
            width: 2,
          });

          const totalHeight = height + (showText ? 20 : 0) + marginTop + marginBottom;
          const scale = (width - 16) / canvas.width;
          const scaledHeight = Math.round(canvas.height * scale);

          ctx.fillStyle = 'white';
          ctx.fillRect(0, 0, width, totalHeight);

          let x = 8;
          if (align === 'center') x = (width - (canvas.width * scale)) / 2;
          if (align === 'right') x = width - (canvas.width * scale) - 8;

          ctx.drawImage(canvas, x, marginTop, canvas.width * scale, scaledHeight);
          resolve(totalHeight);
        } catch (e) {
          ctx.fillStyle = 'white';
          ctx.fillRect(0, 0, width, 60);
          ctx.fillStyle = 'black';
          ctx.fillText('Barkod hatası', 10, 35);
          resolve(60);
        }
      });
    });
  }, []);

  const renderTableJob = useCallback((ctx: CanvasRenderingContext2D, job: any, width: number): number => {
    const rows = job.rows || [];
    const colWidths = job.colWidths;
    const headerRow = job.headerRow !== false;
    const border = job.border !== false;
    const fontSize = job.fontSize || 20;
    const marginTop = job.marginTop || 6;
    const marginBottom = job.marginBottom || 6;

    if (!rows.length) return 10;

    const cols = rows[0].length;
    const cellWidths = colWidths 
      ? colWidths.map((w: any) => Math.floor(w * (width - 16)))
      : Array(cols).fill(Math.floor((width - 16) / cols));

    const rowHeight = (fontSize as number) + 12;
    const sepHeight = 4;
    
    let totalHeight = marginTop + marginBottom;
    for (const row of rows) {
      if (row.every((c: any) => c === '---')) {
        totalHeight += sepHeight;
      } else {
        totalHeight += rowHeight;
      }
    }

    ctx.fillStyle = 'white';
    ctx.fillRect(0, 0, width, totalHeight);

    if (border) {
      ctx.strokeStyle = 'black';
      ctx.lineWidth = 2;
      ctx.strokeRect(8, marginTop, width - 16, totalHeight - marginTop - marginBottom);
    }

    let y = marginTop;
    rows.forEach((row: any, rowIdx: any) => {
      const isHeader = headerRow && rowIdx === 0;
      const isSep = row.every((c: any) => c === '---');

      if (isSep) {
        ctx.beginPath();
        ctx.moveTo(8, y + sepHeight / 2);
        ctx.lineTo(width - 8, y + sepHeight / 2);
        ctx.strokeStyle = 'black';
        ctx.lineWidth = 1;
        ctx.stroke();
        y += sepHeight;
        return;
      }

      if (isHeader) {
        ctx.fillStyle = 'black';
        ctx.fillRect(8, y, width - 16, rowHeight);
      } else if (rowIdx % 2 === 0) {
        ctx.fillStyle = '#e8e8e8';
        ctx.fillRect(8, y, width - 16, rowHeight);
      }

      let x = 12;
      row.forEach((cell: any, colIdx: any) => {
        ctx.fillStyle = isHeader ? 'white' : 'black';
        ctx.font = `${isHeader ? 'bold' : 'normal'} ${fontSize}px system-ui`;
        ctx.fillText(cell, x + 4, y + rowHeight / 2 + (fontSize as number) / 3);
        
        if (border && colIdx < cols - 1) {
          ctx.beginPath();
          ctx.moveTo(x + cellWidths[colIdx], y);
          ctx.lineTo(x + cellWidths[colIdx], y + rowHeight);
          ctx.strokeStyle = isHeader ? 'white' : 'black';
          ctx.lineWidth = 1;
          ctx.stroke();
        }
        
        x += cellWidths[colIdx];
      });

      y += rowHeight;
    });

    return totalHeight;
  }, []);

  const renderBannerJob = useCallback((ctx: CanvasRenderingContext2D, job: any, width: number): number => {
    // Hem direkt hem de content içinden oku
    const content = job.content || {};
    const text = job.text || content.text || 'BANNER';
    const bold = job.bold ?? content.bold ?? true;
    const direction = job.direction || content.direction || 'btt';  // DEFAULT: btt (aşağıdan yukarı)
    const background = job.background || content.background || 'white';
    const textColor = job.textColor || content.textColor || 'black';
    const border = job.border ?? content.border ?? false;
    const marginTop = job.marginTop ?? content.marginTop ?? 0;  // DEFAULT 0
    const marginBottom = job.marginBottom ?? content.marginBottom ?? 0;  // DEFAULT 0
    const fontSize = job.fontSize || content.fontSize || 100;  // DEFAULT 100px

    const padding = 0;  // HİÇ PADDING YOK - BOŞLUK KALMASIN
    const font = `${bold ? 'bold' : ''} ${fontSize}px system-ui, -apple-system, sans-serif`.trim();

    const tempCanvas = document.createElement('canvas');
    const tempCtx = tempCanvas.getContext('2d');
    if (!tempCtx) return marginTop + marginBottom + 100;

    tempCtx.font = font;
    const measuredTextWidth = tempCtx.measureText(text).width;
    const lineHeight = fontSize;  // BOŞLUK YOK - fontSize = lineHeight

    tempCanvas.width  = Math.ceil(measuredTextWidth);  // PADDING YOK
    tempCanvas.height = Math.ceil(lineHeight);  // PADDING YOK

    tempCtx.fillStyle = background;
    tempCtx.fillRect(0, 0, tempCanvas.width, tempCanvas.height);

    if (border) {
      tempCtx.strokeStyle = textColor;
      tempCtx.lineWidth = Math.max(3, fontSize / 15);
      const bPad = padding / 2;
      tempCtx.strokeRect(bPad, bPad, tempCanvas.width - bPad * 2, tempCanvas.height - bPad * 2);
    }

    tempCtx.fillStyle = textColor;
    tempCtx.font = font;
    tempCtx.textAlign = 'center';
    tempCtx.textBaseline = 'middle';
    tempCtx.fillText(text, tempCanvas.width / 2, tempCanvas.height / 2);

    console.log(`Banner: "${text}", fontSize=${fontSize}`);
    console.log(`  tempCanvas: ${tempCanvas.width}x${tempCanvas.height}`);

    const angle = direction === 'ttb' ? -90 : 90;
    const rad = angle * Math.PI / 180;

    const scale = width / tempCanvas.height;
    const rotW = width;
    const rotH = Math.ceil(tempCanvas.width * scale);

    const rotatedCanvas = document.createElement('canvas');
    rotatedCanvas.width  = rotW;
    rotatedCanvas.height = rotH;

    const rotCtx = rotatedCanvas.getContext('2d');
    if (!rotCtx) return marginTop + marginBottom + 100;

    rotCtx.fillStyle = background;
    rotCtx.fillRect(0, 0, rotW, rotH);

    rotCtx.save();
    rotCtx.translate(rotW / 2, rotH / 2);
    rotCtx.rotate(rad);
    rotCtx.drawImage(
      tempCanvas,
      -(tempCanvas.width * scale) / 2,
      -(tempCanvas.height * scale) / 2,
      tempCanvas.width * scale,
      tempCanvas.height * scale
    );
    rotCtx.restore();

    console.log(`  scale=${scale.toFixed(3)}, rotated: ${rotW}x${rotH}`);

    const totalHeight = rotH + marginTop + marginBottom;
    ctx.fillStyle = 'white';
    ctx.fillRect(0, 0, width, totalHeight);
    ctx.drawImage(rotatedCanvas, 0, marginTop, rotW, rotH);

    console.log(`  totalHeight=${totalHeight}`);

    return totalHeight;
  }, []);

  const renderFeedJob = useCallback((ctx: CanvasRenderingContext2D, job: any, width: number): number => {
    const lines = job.lines || 3;
    const height = lines * 16;
    ctx.fillStyle = 'white';
    ctx.fillRect(0, 0, width, height);
    return height;
  }, []);

  const renderBoxJob = useCallback((ctx: CanvasRenderingContext2D, job: any, width: number): number => {
    const text = job.text || '';
    const fontSize = job.fontSize || 22;
    const bold = job.bold || false;
    const align = job.align || 'center';
    const padding = job.padding || 10;
    const boxStyle = job.boxStyle || 'single';
    const marginTop = job.marginTop || 6;
    const marginBottom = job.marginBottom || 6;
    const lineSpacing = job.lineSpacing || 4;

    const font = `${bold ? 'bold' : ''} ${fontSize}px system-ui, -apple-system, sans-serif`.trim();
    const lines = wrapText(text, font, width - padding * 2 - 32);
    const lineHeight = (fontSize as number) * 1.2;
    const innerHeight = lines.length * lineHeight + (lines.length - 1) * lineSpacing;
    const totalHeight = marginTop + marginBottom + innerHeight + padding * 2;

    ctx.fillStyle = 'white';
    ctx.fillRect(0, 0, width, totalHeight);

    const bx = 8;
    const by = marginTop;
    const bw = width - 16;
    const bh = innerHeight + padding * 2;

    ctx.strokeStyle = 'black';
    if (boxStyle === 'double') {
      ctx.lineWidth = 1;
      ctx.strokeRect(bx, by, bw, bh);
      ctx.strokeRect(bx + 3, by + 3, bw - 6, bh - 6);
    } else if (boxStyle === 'rounded') {
      ctx.lineWidth = 2;
      ctx.beginPath();
      ctx.roundRect(bx, by, bw, bh, 8);
      ctx.stroke();
    } else {
      ctx.lineWidth = 2;
      ctx.strokeRect(bx, by, bw, bh);
    }

    ctx.fillStyle = 'black';
    ctx.font = font;
    let y = by + padding + lineHeight;

    for (const line of lines) {
      const textWidth = ctx.measureText(line).width;
      let x = bx + padding;
      
      if (align === 'center') {
        x = bx + (bw - textWidth) / 2;
      } else if (align === 'right') {
        x = bx + bw - padding - textWidth;
      }

      ctx.fillText(line, x, y);
      y += lineHeight + lineSpacing;
    }

    return totalHeight;
  }, [wrapText]);

  const renderJobs = useCallback(async (
    jobs: any[], 
    paperWidth: PaperWidth,
    options?: {
      ditherAlgorithm?: string;
      threshold?: number;
    }
  ): Promise<{
    canvas: HTMLCanvasElement;
    imageData: Uint8Array;
    height: number;
  }> => {
    console.log('═══════════════════════════════════════════════════');
    console.log('🎬 RENDER JOBS BAŞLADI');
    console.log('═══════════════════════════════════════════════════');
    console.log('📊 Jobs count:', jobs.length);
    console.log('📏 Paper width:', paperWidth);
    jobs.forEach((job, idx) => {
      console.log(`\n📦 Job ${idx + 1}/${jobs.length}:`, {
        id: job.id,
        type: job.type,
        name: job.name,
        text: job.text?.substring(0, 50),
        data: job.data?.substring(0, 50),
        hasImageData: !!(job as any).imageData || !!(job.content as any)?.imageData,
        hasContent: !!job.content,
        contentKeys: job.content ? Object.keys(job.content) : []
      });
    });
    console.log('═══════════════════════════════════════════════════\n');
    
    // Auto-insert feed jobs - SADECE SONDA
    const jobsWithFeeds: PrintJob[] = [...jobs];
    
    // Sadece sonda 1 satır feed
    if (jobsWithFeeds.length > 0 && jobsWithFeeds[jobsWithFeeds.length - 1].type !== 'feed') {
      jobsWithFeeds.push({
        id: 'auto-feed-end',
        type: 'feed',
        lines: 1,
      } as any);
    }
    
    console.log('Jobs with auto-feeds:', jobsWithFeeds.length);
    
    const width = PAPER_WIDTHS[paperWidth];
    const canvas = document.createElement('canvas');
    canvas.width = width;
    
    // First pass: calculate total height
    let totalHeight = 0;
    const tempCanvas = document.createElement('canvas');
    tempCanvas.width = width;
    tempCanvas.height = 1000;
    const tempCtx = tempCanvas.getContext('2d');
    if (!tempCtx) throw new Error('Canvas context oluşturulamadı');

    for (const job of jobsWithFeeds) {
      let jobHeight = 0;
      switch (job.type) {
        case 'text':
          jobHeight = renderTextJob(tempCtx, job, width);
          break;
        case 'separator':
          jobHeight = renderSeparatorJob(tempCtx, job, width);
          break;
        case 'feed':
          jobHeight = renderFeedJob(tempCtx, job, width);
          break;
        case 'box':
          jobHeight = renderBoxJob(tempCtx, job, width);
          break;
        case 'table':
          jobHeight = renderTableJob(tempCtx, job, width);
          break;
        case 'banner':
          jobHeight = renderBannerJob(tempCtx, job, width);
          break;
        case 'image':
          // CRITICAL FIX: AWAIT image height calculation!
          const imageContent = job.content as any;
          const imageData = job.imageData || imageContent?.imageData;
          console.log('📐 Calculating image height, imageData exists:', !!imageData);
          if (imageData) {
            // Load image and get actual dimensions - AWAIT THIS!
            try {
              const img = await new Promise<HTMLImageElement>((resolve, reject) => {
                const image = new Image();
                image.onload = () => resolve(image);
                image.onerror = () => reject(new Error('Image load failed'));
                image.src = imageData;
              });
              
              const marginTop = job.marginTop || imageContent?.marginTop || 8;
              const marginBottom = job.marginBottom || imageContent?.marginBottom || 8;
              const rotate = job.rotate || imageContent?.rotate || 0;
              const crop = job.crop || imageContent?.crop;
              
              // Calculate source dimensions (with crop if defined)
              let sw = img.width, sh = img.height;
              if (crop) {
                sw = (crop.width / 100) * img.width;
                sh = (crop.height / 100) * img.height;
              }
              
              // Calculate aspect ratio (considering rotation)
              let sourceAspect = sw / sh;
              if (rotate === 90 || rotate === 270) {
                sourceAspect = sh / sw; // Swap aspect ratio for 90/270 rotation
              }
              
              // Calculate final height maintaining aspect ratio
              const finalWidth = width;
              const finalHeight = Math.round(finalWidth / sourceAspect);
              
              jobHeight = finalHeight + marginTop + marginBottom;
              
              console.log(`📐 Image actual size: ${img.width}x${img.height}, crop: ${sw}x${sh}, aspect: ${sourceAspect.toFixed(2)}, final: ${finalWidth}x${finalHeight}, total with margins: ${jobHeight}`);
            } catch (err) {
              console.warn('Failed to load image for height calculation:', err);
              jobHeight = 100;
            }
          } else {
            console.warn('No image data found in job');
            jobHeight = 100;
          }
          break;
        case 'qr':
          jobHeight = (job.size || 200) + (job.marginTop || 8) + (job.marginBottom || 8) + (job.label ? 30 : 0);
          break;
        case 'barcode':
          jobHeight = (job.height || 60) + (job.marginTop || 8) + (job.marginBottom || 8) + (job.showText !== false ? 20 : 0);
          break;
        default:
          jobHeight = 100; // Estimate
      }
      totalHeight += jobHeight;
      console.log(`Job ${job.type} height: ${jobHeight}, running total: ${totalHeight}`);
    }

    // Set final canvas height with minimum guarantee
    const MIN_HEIGHT = 200; // Minimum 200 pixels for printer to work
    canvas.height = Math.max(totalHeight, MIN_HEIGHT);
    console.log(`Canvas height set to: ${canvas.height} (calculated: ${totalHeight})`);
    
    const ctx = canvas.getContext('2d');
    if (!ctx) throw new Error('Canvas context oluşturulamadı');
    
    // Fill entire canvas with white background
    ctx.fillStyle = 'white';
    ctx.fillRect(0, 0, canvas.width, canvas.height);

    // Second pass: render all jobs
    // CRITICAL FIX: Tüm job'lar sırayla render edilmeli (async job'lar için await)
    let y = 0;
    for (const job of jobsWithFeeds) {
      ctx.save();
      ctx.translate(0, y);
      
      let jobHeight = 0;
      switch (job.type) {
        case 'text':
          jobHeight = renderTextJob(ctx, job, width);
          break;
        case 'separator':
          jobHeight = renderSeparatorJob(ctx, job, width);
          break;
        case 'image':
          console.log('🎨 Rendering image job:', {
            hasImageData: !!job.imageData,
            imageDataType: typeof job.imageData,
            imageDataStart: job.imageData?.substring(0, 50)
          });
          jobHeight = await renderImageJob(ctx, job, width);
          console.log(`✅ Image job rendered, height: ${jobHeight}, next y: ${y + jobHeight}`);
          break;
        case 'qr':
          jobHeight = await renderQRJob(ctx, job, width);
          console.log(`✅ QR job rendered, height: ${jobHeight}, next y: ${y + jobHeight}`);
          break;
        case 'barcode':
          jobHeight = await renderBarcodeJob(ctx, job, width);
          console.log(`✅ Barcode job rendered, height: ${jobHeight}, next y: ${y + jobHeight}`);
          break;
        case 'table':
          jobHeight = renderTableJob(ctx, job, width);
          break;
        case 'banner':
          jobHeight = renderBannerJob(ctx, job, width);
          break;
        case 'feed':
          jobHeight = renderFeedJob(ctx, job, width);
          break;
        case 'box':
          jobHeight = renderBoxJob(ctx, job, width);
          break;
      }
      
      ctx.restore();
      y += jobHeight;
      console.log(`📍 Job ${job.type} completed, y position now: ${y}`);
    }

    // Convert to printer format
    const finalImageData = ctx.getImageData(0, 0, width, canvas.height);
    
    console.log('=== IMAGE DATA ANALYSIS ===');
    console.log('ImageData dimensions:', finalImageData.width, 'x', finalImageData.height);
    console.log('ImageData.data length:', finalImageData.data.length);
    
    // Sample some pixels to see if we have content
    const samplePixels = [];
    for (let i = 0; i < Math.min(100, finalImageData.data.length); i += 4) {
      samplePixels.push(finalImageData.data[i]); // R value
    }
    console.log('First 25 pixel R values:', samplePixels.slice(0, 25));
    
    const grayData = imageDataToGrayscale(finalImageData);
    console.log('Grayscale data length:', grayData.data.length);
    console.log('First 25 gray values:', Array.from(grayData.data.slice(0, 25)));
    
    // ✅ KULLANICI AYARLARINI KULLAN (varsa), yoksa default
    const ditherMethod = options?.ditherAlgorithm || 'steinberg';
    const ditherThreshold = options?.threshold ?? 128;
    console.log(`🎨 Dithering: method=${ditherMethod}, threshold=${ditherThreshold}`);
    
    const dithered = applyDither(grayData, ditherMethod as any, ditherThreshold);
    console.log('Dithered data length:', dithered.data.length);
    console.log('First 25 dithered values:', Array.from(dithered.data.slice(0, 25)));
    
    const printerData = encodeToPrinterFormat(dithered, width);

    console.log('=== RENDER TAMAMLANDI ===');
    console.log('Total height:', totalHeight);
    console.log('Canvas height:', canvas.height);
    console.log('Printer data length:', printerData.length);
    console.log('First 100 bytes:', Array.from(printerData.slice(0, 100)));
    console.log('Bytes 500-600:', Array.from(printerData.slice(500, 600)));
    console.log('Last 100 bytes:', Array.from(printerData.slice(-100)));
    
    // Check if data is all zeros
    const nonZeroCount = printerData.filter(b => b !== 0).length;
    console.log(`Non-zero bytes: ${nonZeroCount}/${printerData.length} (${(nonZeroCount/printerData.length*100).toFixed(1)}%)`);
    
    // Analyze byte patterns
    const byteFrequency: {[key: number]: number} = {};
    for (const byte of printerData) {
      byteFrequency[byte] = (byteFrequency[byte] || 0) + 1;
    }
    const topBytes = Object.entries(byteFrequency)
      .sort((a, b) => b[1] - a[1])
      .slice(0, 10)
      .map(([byte, count]) => `0x${parseInt(byte).toString(16).padStart(2, '0')}:${count}`);
    console.log('Top 10 byte values:', topBytes.join(', '));

    // Calculate actual row count from printer data
    const paperWidthPx = PAPER_WIDTHS[paperWidth];
    const bytesPerRow = Math.ceil(paperWidthPx / 8);
    const actualRowCount = Math.floor(printerData.length / bytesPerRow);
    
    console.log('=== FINAL ROW COUNT ===');
    console.log('Canvas height:', canvas.height);
    console.log('Printer data length:', printerData.length);
    console.log('Bytes per row:', bytesPerRow);
    console.log('Actual row count:', actualRowCount);

    return {
      canvas,
      imageData: printerData,
      height: actualRowCount  // Return actual row count from data, not canvas height!
    };
  }, [renderTextJob, renderSeparatorJob, renderImageJob, renderQRJob, renderBarcodeJob, renderTableJob, renderBannerJob, renderFeedJob, renderBoxJob]);

  return {
    renderJobs,
    canvasRef
  };
}
