package com.mxw01.printpro.sound;

import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

@CapacitorPlugin(name = "SoundPicker")
public class SoundPickerPlugin extends Plugin {

    private static final String TAG = "SoundPickerPlugin";
    private static final int PICK_SOUND_REQUEST = 1001;
    private PluginCall pendingCall;
    private ActivityResultLauncher<Intent> soundPickerLauncher;

    @Override
    public void load() {
        super.load();
        
        // Modern Activity Result API kullan
        soundPickerLauncher = getActivity().registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            this::handleSoundPickerResult
        );
    }

    private void handleSoundPickerResult(ActivityResult result) {
        if (pendingCall == null) {
            Log.e(TAG, "Pending call null!");
            return;
        }
        
        Log.d(TAG, "Sound picker result - resultCode: " + result.getResultCode());
        
        if (result.getResultCode() == android.app.Activity.RESULT_OK && result.getData() != null) {
            Uri uri = result.getData().getData();
            if (uri != null) {
                try {
                    Log.d(TAG, "Seçilen dosya URI: " + uri.toString());
                    String fileName = getFileName(uri);
                    Log.d(TAG, "Dosya adı: " + fileName);
                    
                    JSObject ret = new JSObject();
                    ret.put("path", uri.toString());
                    ret.put("name", fileName);
                    pendingCall.resolve(ret);
                } catch (Exception e) {
                    Log.e(TAG, "Dosya bilgisi alma hatası", e);
                    pendingCall.reject("Error getting file info: " + e.getMessage());
                }
            } else {
                Log.e(TAG, "URI null!");
                pendingCall.reject("No file URI received");
            }
        } else {
            Log.d(TAG, "Dosya seçimi iptal edildi");
            pendingCall.reject("File selection cancelled");
        }
        
        pendingCall = null;
    }

    @PluginMethod
    public void pickSoundFile(PluginCall call) {
        pendingCall = call;
        
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("audio/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        
        Log.d(TAG, "Ses dosyası seçici başlatılıyor (Modern API)...");
        
        try {
            soundPickerLauncher.launch(intent);
        } catch (Exception e) {
            Log.e(TAG, "Sound picker başlatma hatası", e);
            call.reject("Failed to start sound picker: " + e.getMessage());
            pendingCall = null;
        }
    }

    @PluginMethod
    public void copySoundToAssets(PluginCall call) {
        String sourcePath = call.getString("sourcePath");
        String fileName = call.getString("fileName", "donation_sound.mp3");
        
        if (sourcePath == null) {
            call.reject("Source path is required");
            return;
        }

        try {
            InputStream inputStream = null;
            
            // Assets'ten kopyalama durumu - URI scheme kullanmadan direkt assets'ten oku
            if (sourcePath.startsWith("android_asset://sounds/")) {
                String assetFileName = sourcePath.replace("android_asset://sounds/", "");
                Log.d(TAG, "Assets'ten kopyalanıyor: " + assetFileName);
                inputStream = getContext().getAssets().open("sounds/" + assetFileName);
            } 
            // Preset sound seçimi - direkt dosya adı verilmişse
            else if (!sourcePath.contains("/") && sourcePath.endsWith(".mp3")) {
                Log.d(TAG, "Preset ses dosyası kopyalanıyor: " + sourcePath);
                inputStream = getContext().getAssets().open("sounds/" + sourcePath);
            }
            // External dosyadan kopyalama durumu
            else {
                Uri sourceUri = Uri.parse(sourcePath);
                Log.d(TAG, "External dosyadan kopyalanıyor: " + sourcePath);
                inputStream = getContext().getContentResolver().openInputStream(sourceUri);
            }
            
            if (inputStream != null) {
                // Internal storage'a kopyala - MediaPlayer'ın erişebileceği bir yere
                File internalDir = new File(getContext().getFilesDir(), "sounds");
                if (!internalDir.exists()) {
                    internalDir.mkdirs();
                }
                
                File destFile = new File(internalDir, fileName);
                FileOutputStream outputStream = new FileOutputStream(destFile);
                
                byte[] buffer = new byte[1024];
                int length;
                while ((length = inputStream.read(buffer)) > 0) {
                    outputStream.write(buffer, 0, length);
                }
                
                inputStream.close();
                outputStream.close();
                
                Log.d(TAG, "Ses dosyası kopyalandı: " + destFile.getAbsolutePath());
                
                JSObject ret = new JSObject();
                ret.put("success", true);
                ret.put("path", destFile.getAbsolutePath());
                call.resolve(ret);
            } else {
                call.reject("Could not open source file");
            }
        } catch (Exception e) {
            Log.e(TAG, "Ses dosyası kopyalama hatası", e);
            call.reject("Error copying sound file: " + e.getMessage());
        }
    }

    @PluginMethod
    public void getCurrentSoundPath(PluginCall call) {
        File soundsDir = new File(getContext().getFilesDir(), "sounds");
        File soundFile = new File(soundsDir, "donation_sound.mp3");
        
        JSObject ret = new JSObject();
        if (soundFile.exists()) {
            ret.put("path", soundFile.getAbsolutePath());
        } else {
            ret.put("path", "android_asset://donation_sound.mp3");
        }
        call.resolve(ret);
    }

    private String getFileName(Uri uri) {
        String fileName = "unknown";
        try {
            android.database.Cursor cursor = getContext().getContentResolver().query(uri, null, null, null, null);
            if (cursor != null) {
                int nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    fileName = cursor.getString(nameIndex);
                }
                cursor.close();
            }
        } catch (Exception e) {
            Log.w(TAG, "Could not get file name", e);
        }
        return fileName;
    }
}