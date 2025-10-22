package com.spozebra.zebrarfidsledsample.rfid

import android.content.Context
import android.util.Log
import com.spozebra.zebrarfidsledsample.ScanConnectionEnum
import com.zebra.rfid.api3.*
import java.util.*

class RFIDReaderInterface(var listener: IRFIDReaderListener?) : RfidEventsListener {

    private var readers: Readers? = null
    var reader: RFIDReader? = null
    private val TAG = "RFIDReaderInterface"

    fun connect(context: Context, scanConnectionMode: ScanConnectionEnum): Boolean {
        if (reader?.isConnected == true) {
            Log.d(TAG, "RFID reader already connected. Updating trigger mode.")
            updateTriggerMode(scanConnectionMode)
            return true
        }
        
        readers = Readers(context, ENUM_TRANSPORT.ALL)
        try {
            val availableRFIDReaderList = readers?.GetAvailableRFIDReaderList()
            if (availableRFIDReaderList != null && availableRFIDReaderList.isNotEmpty()) {
                reader = availableRFIDReaderList[0].rfidReader
                if (reader != null && !reader!!.isConnected) {
                    Log.d(TAG, "Connecting to RFID reader.")
                    reader!!.connect()
                    configureReader(scanConnectionMode)
                    Log.d(TAG, "RFID reader connected successfully.")
                    return true
                } else if (reader != null && reader!!.isConnected) {
                    Log.d(TAG, "RFID reader already connected during initial attempt.")
                    configureReader(scanConnectionMode)
                    return true
                }
            } else {
                Log.w(TAG, "No RFID readers found.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error connecting to RFID reader: ${e.message}", e)
        }
        return false
    }

    fun updateTriggerMode(scanConnectionMode: ScanConnectionEnum) {
        reader?.let { rfidReader ->
            if (rfidReader.isConnected) {
                try {
                    if (scanConnectionMode == ScanConnectionEnum.SledScan) {
                        rfidReader.Config.setKeylayoutType(ENUM_KEYLAYOUT_TYPE.UPPER_TRIGGER_FOR_SLED_SCAN)
                        Log.d(TAG, "Trigger mode set to SledScan.")
                    } else {
                        rfidReader.Config.setKeylayoutType(ENUM_KEYLAYOUT_TYPE.UPPER_TRIGGER_FOR_SCAN)
                        Log.d(TAG, "Trigger mode set to TerminalScan.")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error updating trigger mode: ${e.message}", e)
                }
            }
        }
    }

    private fun configureReader(scanConnectionMode: ScanConnectionEnum) {
        reader?.let { rfidReader ->
            if (rfidReader.isConnected) {
                try {
                    rfidReader.Events.addEventsListener(this)
                    rfidReader.Events.setHandheldEvent(true)
                    rfidReader.Events.setTagReadEvent(true)
                    rfidReader.Events.setAttachTagDataWithReadEvent(false)
                    updateTriggerMode(scanConnectionMode)
                    Log.d(TAG, "RFID reader configured successfully. Listeners set.")
                } catch (e: Exception) {
                    Log.e(TAG, "Error configuring RFID reader: ${e.message}", e)
                }
            }
        }
    }

    override fun eventStatusNotify(rfidStatusEvents: RfidStatusEvents) {
        if (rfidStatusEvents.StatusEventData.statusEventType === STATUS_EVENT_TYPE.HANDHELD_TRIGGER_EVENT) {
            if (rfidStatusEvents.StatusEventData.HandheldTriggerEventData.handheldEvent === HANDHELD_TRIGGER_EVENT_TYPE.HANDHELD_TRIGGER_PRESSED) {
                Log.d(TAG, "Trigger PRESSED event received.")
                listener?.triggerPressed()
                try { 
                    reader?.Actions?.Inventory?.perform() 
                } catch (e: Exception) { Log.e(TAG, "Error performing inventory: ${e.message}", e) }
            } else if (rfidStatusEvents.StatusEventData.HandheldTriggerEventData.handheldEvent === HANDHELD_TRIGGER_EVENT_TYPE.HANDHELD_TRIGGER_RELEASED) {
                Log.d(TAG, "Trigger RELEASED event received.")
                try { 
                    reader?.Actions?.Inventory?.stop() 
                } catch (e: Exception) { Log.e(TAG, "Error stopping inventory: ${e.message}", e) }
                listener?.triggerReleased()
            }
        }
    }

    override fun eventReadNotify(e: RfidReadEvents) {
        val readTags = reader?.Actions?.getReadTags(100)
        if (readTags != null) {
            Log.d(TAG, "Received ${readTags.size} tags.")
            for (tag in readTags) {
                listener?.newTagRead(tag.tagID)
            }
        }
    }

    fun onDestroy() {
        try {
            reader?.Events?.removeEventsListener(this)
            reader?.disconnect()
            readers?.Dispose()
            Log.d(TAG, "RFID reader gracefully destroyed.")
        } catch (e: Exception) {
            Log.e(TAG, "Error during RFID reader onDestroy: ${e.message}", e)
        }
    }
}