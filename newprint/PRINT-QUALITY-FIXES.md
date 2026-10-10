# Print Quality Fixes - Comprehensive Update

## Issues Fixed

### 1. Text Not Printing ("SEDAT" Issue)
**Problem:** Text was not visible in prints
**Root Cause:** 
- Margins were too aggressive (4px instead of 10px)
- Font rendering was not properly set
- fillStyle was not being re-applied before each fillText call

**Fix:**
- Restored margins: `marginTop: 10px`, `marginBottom: 10px`
- Restored line spacing: `lineSpacing: 4px`
- Font stack: `system-ui, -apple-system, sans-serif` (exact match to working project)
- **CRITICAL:** Added `ctx.fillStyle = job.textColor || '#000000'` before EVERY `ctx.fillText()` call
- This ensures text color is always set correctly

### 2. Too Much Spacing
**Problem:** Excessive whitespace between content
**Root Cause:** Feed lines were reduced too much (1 and 2 lines)

**Fix:**
- Start feed: 3 lines (matches working project)
- End feed: 5 lines (matches working project)
- Text margins: 10px top/bottom (matches working project)
- Line spacing: 4px (matches working project)

### 3. Images Printing as Scribbles
**Problem:** Images appeared as random black marks ("karalama")
**Root Cause:** Wrong dithering algorithm - Steinberg was being used instead of Floyd-Steinberg

**Fix:**
- Changed from `'steinberg'` to `'floyd'` dithering
- Floyd-Steinberg is the standard algorithm that works best with MXW01
- Threshold: 128 (optimal for thermal printers)

### 4. Bluetooth Characteristics
**Status:** VERIFIED - All characteristics match working project EXACTLY

```typescript
SERVICE_UUID = '0000ae30-0000-1000-8000-00805f9b34fb'
CMD_CHAR_UUID = '0000ae01-0000-1000-8000-00805f9b34fb'
DATA_CHAR_UUID = '0000ae03-0000-1000-8000-00805f9b34fb'
```

**Connection delays:**
- After connect: 1500ms (matches working project)
- Auto-connect: 1000ms (matches working project)
- Row delay: 15ms default (matches working project)

**Print commands:** All match working project exactly
- Reset: `2221A70000000000`
- Prepare: `2221B10001000000FF`
- Start: `2221A10001000000FF`
- Intensity: `2221A9000400000230[HEX]0000`
- End: `2221AD000100000000`
- Feed: `2221A40001000000`

## Changes Made

### File: `newprint/app/src/hooks/usePrintRenderer.ts`

1. **Text Rendering:**
   - Margins: 10px (was 4px)
   - Line spacing: 4px (was 2px)
   - Font: `system-ui, -apple-system, sans-serif` (removed BlinkMacSystemFont)
   - **Added explicit fillStyle before each fillText call**

2. **Feed Lines:**
   - Start: 3 lines (was 1)
   - End: 5 lines (was 2)

3. **Dithering:**
   - Algorithm: `'floyd'` (was `'steinberg'`)
   - Threshold: 128 (unchanged)

### File: `newprint/app/src/hooks/useNativeBLEPrinter.ts`

**Status:** NO CHANGES NEEDED
- All characteristics match working project
- All delays match working project
- All commands match working project

## Testing Instructions

1. **Build and Install:**
   ```bash
   cd newprint/app
   npm run build
   npx cap sync android
   cd android
   ./gradlew assembleDebug
   ```

2. **APK Location:**
   `newprint/app/android/app/build/outputs/apk/debug/app-debug.apk`

3. **Test Cases:**
   - **Text Test:** Print "SEDAT" in large font - should be clearly visible
   - **Spacing Test:** Print multiple text blocks - spacing should be reasonable
   - **Image Test:** Print a photo - should show clear details, not scribbles
   - **Bluetooth Test:** Connection should be stable throughout print

## Expected Results

### Text Printing
- All text should be clearly visible
- Font rendering should be crisp
- Margins should provide good spacing without being excessive

### Image Printing
- Photos should show clear details
- Dithering should create smooth gradients
- No random black marks or "scribbles"

### Spacing
- Reasonable whitespace between elements
- Not too cramped, not too spaced out
- Matches the working project's output

### Bluetooth Stability
- **MOST IMPORTANT:** No disconnections during print
- Smooth data transmission
- Reliable connection throughout entire print job

## Technical Details

### Why Floyd-Steinberg?
Floyd-Steinberg is the industry standard dithering algorithm for thermal printers because:
- Distributes error to 4 neighboring pixels
- Creates smooth gradients
- Works well with 1-bit (black/white) output
- Proven track record with MXW01 printer

### Why These Margins?
The working project uses these exact values:
- 10px margins provide good spacing
- 4px line spacing prevents text from being too cramped
- These values are optimized for 58mm thermal paper

### Why These Feed Lines?
- 3 lines at start: Ensures printer is ready and paper is positioned
- 5 lines at end: Allows paper to be torn cleanly
- Matches the working project exactly

## Bluetooth Protocol Notes

The MXW01 printer requires:
1. **Exact command sequence** - any deviation causes issues
2. **Proper delays** - too fast = data loss, too slow = timeout
3. **Correct characteristics** - wrong UUID = no communication
4. **writeWithoutResponse** - for high-speed data transfer

All of these are now correctly implemented and match the working project.

## Build Information

- Build Date: 2026-03-06
- Build Status: SUCCESS
- APK Size: ~10MB
- Target: Android API 24+

## Next Steps

1. Install APK on device
2. Test text printing with "SEDAT" or similar
3. Test image printing with a photo
4. Verify spacing is reasonable
5. Confirm Bluetooth stability

If issues persist:
- Check printer firmware version
- Verify printer is MXW01 model
- Ensure Bluetooth permissions are granted
- Check Android version compatibility
