package com.spozebra.zebrarfidsledsample.rfid

import android.content.Context
import android.util.Log
import com.spozebra.zebrarfidsledsample.ScanConnectionEnum
import com.spozebra.zebrarfidsledsample.barcode.TagReadListener
import com.zebra.rfid.api3.*

class RFIDReaderInterface(
    private val context: Context
) : RfidEventsListener {

    var listener: TagReadListener? = null
    private var readers: Readers? = null
    private var reader: RFIDReader? = null

    fun connect(scanConnectionMode: ScanConnectionEnum): Boolean {
        if (reader?.isConnected == true) {
            updateTriggerMode(scanConnectionMode)
            return true
        }

        readers = Readers(context, ENUM_TRANSPORT.ALL)
        try {
            val availableRFIDReaderList = readers?.GetAvailableRFIDReaderList()
            if (!availableRFIDReaderList.isNullOrEmpty()) {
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
        try {
            reader?.Config?.setKeylayoutType(
                if (scanConnectionMode == ScanConnectionEnum.SledScan)
                    ENUM_KEYLAYOUT_TYPE.UPPER_TRIGGER_FOR_SLED_SCAN
                else
                    ENUM_KEYLAYOUT_TYPE.UPPER_TRIGGER_FOR_SCAN
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun configureReader(scanConnectionMode: ScanConnectionEnum) {
        try {
            reader?.let { rfidReader ->
                if (rfidReader.isConnected) {
                    rfidReader.Events.addEventsListener(this)
                    rfidReader.Events.setHandheldEvent(true)
                    rfidReader.Events.setTagReadEvent(true)
                    rfidReader.Events.setAttachTagDataWithReadEvent(false)
                    updateTriggerMode(scanConnectionMode)
                    Log.d("RFIDReaderInterface", "✅ Reader configurato correttamente")
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun eventStatusNotify(rfidStatusEvents: RfidStatusEvents) {
        try {
            if (rfidStatusEvents.StatusEventData.statusEventType == STATUS_EVENT_TYPE.HANDHELD_TRIGGER_EVENT) {
                when (rfidStatusEvents.StatusEventData.HandheldTriggerEventData.handheldEvent) {
                    HANDHELD_TRIGGER_EVENT_TYPE.HANDHELD_TRIGGER_PRESSED -> {
                        listener?.onTriggerPressed()
                        reader?.Actions?.Inventory?.perform()
                    }
                    HANDHELD_TRIGGER_EVENT_TYPE.HANDHELD_TRIGGER_RELEASED -> {
                        reader?.Actions?.Inventory?.stop()
                        listener?.onTriggerReleased()
                    }
                    else -> {}
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun eventReadNotify(e: RfidReadEvents) {
        try {
            val readTags = reader?.Actions?.getReadTags(100)
            readTags?.forEach { tag ->
                listener?.onTagRead(tag.tagID)
            }
        } catch (ex: Exception) {
            ex.printStackTrace()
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
