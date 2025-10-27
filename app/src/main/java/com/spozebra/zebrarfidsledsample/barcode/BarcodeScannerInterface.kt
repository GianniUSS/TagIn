package com.spozebra.zebrarfidsledsample.barcode

import android.content.Context
import com.zebra.scannercontrol.*
import java.util.ArrayList

class BarcodeScannerInterface(private val context: Context, var listener: IBarcodeScannedListener?) : IDcsSdkApiDelegate {

    private var sdkHandler: SDKHandler? = null
    private val scannerInfoList = ArrayList<DCSScannerInfo>()

    fun initialize() {
        if (sdkHandler == null) {
            sdkHandler = SDKHandler(context)
        }
        sdkHandler!!.dcssdkSetDelegate(this)

        var notificationsMask = 0
        notificationsMask = notificationsMask or (DCSSDKDefs.DCSSDK_EVENT.DCSSDK_EVENT_SCANNER_APPEARANCE.value or
                DCSSDKDefs.DCSSDK_EVENT.DCSSDK_EVENT_SCANNER_DISAPPEARANCE.value)
        notificationsMask = notificationsMask or (DCSSDKDefs.DCSSDK_EVENT.DCSSDK_EVENT_SESSION_ESTABLISHMENT.value or
                DCSSDKDefs.DCSSDK_EVENT.DCSSDK_EVENT_SESSION_TERMINATION.value)
        notificationsMask = notificationsMask or DCSSDKDefs.DCSSDK_EVENT.DCSSDK_EVENT_BARCODE.value

        sdkHandler!!.dcssdkSubsribeForEvents(notificationsMask)
        sdkHandler!!.dcssdkEnableAvailableScannersDetection(true)
    }
    
    fun getAvailableScanners(context: Context): ArrayList<DCSScannerInfo> {
        sdkHandler!!.dcssdkGetAvailableScannersList(scannerInfoList)
        return scannerInfoList
    }

    fun connectToScanner(scannerID: Int): Boolean {
        return try {
            val scanner = scannerInfoList.first { it.scannerID == scannerID }
            if (scanner.isActive) {
                return true
            }
            sdkHandler!!.dcssdkEstablishCommunicationSession(scanner.scannerID) == DCSSDKDefs.DCSSDK_RESULT.DCSSDK_RESULT_SUCCESS
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun onDestroy() {
        sdkHandler = null
    }

    override fun dcssdkEventBarcode(p0: ByteArray?, p1: Int, p2: Int) {
        val barcode = String(p0!!)
        listener?.newBarcodeScanned(barcode)
    }

    // Metodi dell'interfaccia non usati
    override fun dcssdkEventScannerAppeared(p0: DCSScannerInfo?) {}
    override fun dcssdkEventScannerDisappeared(p0: Int) {}
    override fun dcssdkEventCommunicationSessionEstablished(p0: DCSScannerInfo?) {}
    override fun dcssdkEventCommunicationSessionTerminated(p0: Int) {}
    override fun dcssdkEventImage(p0: ByteArray?, p1: Int) {}
    override fun dcssdkEventVideo(p0: ByteArray?, p1: Int) {}
    override fun dcssdkEventBinaryData(p0: ByteArray?, p1: Int) {}
    override fun dcssdkEventFirmwareUpdate(p0: FirmwareUpdateEvent?) {}
    override fun dcssdkEventAuxScannerAppeared(p0: DCSScannerInfo?, p1: DCSScannerInfo?) {}
}