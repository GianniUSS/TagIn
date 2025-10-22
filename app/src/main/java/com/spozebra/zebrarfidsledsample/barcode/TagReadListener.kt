package com.spozebra.zebrarfidsledsample.barcode

interface TagReadListener {
    fun onTagRead(epc: String)
    fun onTriggerPressed()
    fun onTriggerReleased()
}
