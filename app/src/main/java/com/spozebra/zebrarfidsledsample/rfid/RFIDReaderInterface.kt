package com.spozebra.zebrarfidsledsample.rfid

import android.content.Context
import com.spozebra.zebrarfidsledsample.ScanConnectionEnum
import com.zebra.rfid.api3.*
import java.util.*

class RFIDReaderInterface(var listener: IRFIDReaderListener?) : RfidEventsListener {

    private var readers: Readers? = null
    var reader: RFIDReader? = null

    fun connect(context: Context, scanConnectionMode: ScanConnectionEnum): Boolean {
        if (reader?.isConnected == true) {
            updateTriggerMode(scanConnectionMode)
            return true
        }
        
        readers = Readers(context, ENUM_TRANSPORT.ALL)
        try {
            val availableRFIDReaderList = readers?.GetAvailableRFIDReaderList()
            if (availableRFIDReaderList != null && availableRFIDReaderList.isNotEmpty()) {
                reader = availableRFIDReaderList[0].rfidReader
                if (reader != null && !reader!!.isConnected) {
                    reader!!.connect()
                    configureReader(scanConnectionMode)
                    return true
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }

    fun updateTriggerMode(scanConnectionMode: ScanConnectionEnum) {
        reader?.let { rfidReader ->
            if (rfidReader.isConnected) {
                try {
                    if (scanConnectionMode == ScanConnectionEnum.SledScan) {
                        rfidReader.Config.setKeylayoutType(ENUM_KEYLAYOUT_TYPE.UPPER_TRIGGER_FOR_SLED_SCAN)
                    } else {
                        rfidReader.Config.setKeylayoutType(ENUM_KEYLAYOUT_TYPE.UPPER_TRIGGER_FOR_SCAN)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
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
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    override fun eventStatusNotify(rfidStatusEvents: RfidStatusEvents) {
        if (rfidStatusEvents.StatusEventData.statusEventType === STATUS_EVENT_TYPE.HANDHELD_TRIGGER_EVENT) {
            if (rfidStatusEvents.StatusEventData.HandheldTriggerEventData.handheldEvent === HANDHELD_TRIGGER_EVENT_TYPE.HANDHELD_TRIGGER_PRESSED) {
                listener?.triggerPressed()
                try { reader?.Actions?.Inventory?.perform() } catch (e: Exception) { e.printStackTrace() }
            } else if (rfidStatusEvents.StatusEventData.HandheldTriggerEventData.handheldEvent === HANDHELD_TRIGGER_EVENT_TYPE.HANDHELD_TRIGGER_RELEASED) {
                try { reader?.Actions?.Inventory?.stop() } catch (e: Exception) { e.printStackTrace() }
                listener?.triggerReleased()
            }
        }
    }

    override fun eventReadNotify(e: RfidReadEvents) {
        val readTags = reader?.Actions?.getReadTags(100)
        if (readTags != null) {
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
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}