package com.mxw01.printpro.bluetooth

import android.content.Context
import android.util.Log

private const val TAG = "BluetoothSpeakerManager"

/**
 * Singleton manager for Bluetooth speaker functionality.
 * Provides centralized access to BluetoothRawAudioStream.
 */
class BluetoothSpeakerManager private constructor(private val context: Context) {

    private var audioStream: BluetoothRawAudioStream? = null

    companion object {
        @Volatile
        private var instance: BluetoothSpeakerManager? = null

        @JvmStatic
        fun getInstance(context: Context): BluetoothSpeakerManager {
            return instance ?: synchronized(this) {
                instance ?: BluetoothSpeakerManager(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }

    fun initialize() {
        Log.d(TAG, "BluetoothSpeakerManager initialized")
        // Lazy initialization - stream will be created when needed
    }

    fun getAudioStream(): BluetoothRawAudioStream {
        return audioStream ?: synchronized(this) {
            audioStream ?: BluetoothRawAudioStream(context).also {
                audioStream = it
            }
        }
    }

    fun release() {
        audioStream?.release()
        audioStream = null
    }
}
