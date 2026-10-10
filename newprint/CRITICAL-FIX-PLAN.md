# Critical Fix Plan

## Problem Analysis from Images

### Image 1: Text "SEDAT" not printing
- Text is visible in preview but not on paper
- This means rendering is OK, but print data conversion is wrong

### Image 2: Image printing as scribbles
- Image shows as random black marks
- Dithering algorithm is producing bad output

## Root Causes

### 1. Text Not Printing
The working app uses FLAT structure:
```typescript
interface PrintJob {
  text?: string;
  fontSize?: number;
  // ... all properties directly on job
}

// Usage:
const text = job.text;
const fontSize = job.fontSize;
```

Newprint uses NESTED structure:
```typescript
interface PrintJob {
  type: string;
  content: TextJob | ImageJob | ...;
}

interface TextJob {
  text: string;
  fontSize: number;
}

// Usage:
const text = (job.content as TextJob).text;
const fontSize = (job.content as TextJob).fontSize;
```

### 2. Image Scribbles
Working app uses: `applyDither(grayData, 'steinberg', 128)`
Newprint uses: `applyDithering(processedImageData, 'floyd', 128)`

Different function names and algorithms!

## Solution

We have 3 options:

### Option A: Convert newprint to flat structure (BEST but LONG)
- Copy working app's types
- Update all components to use flat structure
- Time: 30+ minutes
- Risk: High (many files to change)

### Option B: Keep nested structure, fix render logic (MEDIUM)
- Keep newprint's structure
- Fix render functions to extract from content object correctly
- Ensure dithering matches working app
- Time: 10 minutes
- Risk: Medium

### Option C: Create adapter layer (QUICK but HACKY)
- Convert nested to flat before rendering
- Use working app's render functions as-is
- Time: 5 minutes
- Risk: Low

## Recommended: Option B

Fix the render functions to work with newprint's structure while using working app's EXACT rendering logic.

### Changes Needed:

1. **usePrintRenderer.ts - renderTextJob**
   - Extract text from `job.content as TextJob`
   - Use EXACT same font, margins, spacing as working app
   - Ensure fillStyle is set before EVERY fillText

2. **usePrintRenderer.ts - renderJobs**
   - Use 'floyd' dithering (not 'steinberg')
   - Feed lines: 3 at start, 5 at end
   - Ensure grayscale conversion is correct

3. **lib/dithering.ts**
   - Verify Floyd-Steinberg implementation matches working app
   - Ensure encodeToPrinterFormat is identical

## Implementation

See IMPLEMENTATION.md for step-by-step fixes.
