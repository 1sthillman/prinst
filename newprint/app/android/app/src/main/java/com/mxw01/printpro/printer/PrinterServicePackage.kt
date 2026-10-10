package com.mxw01.printpro.printer

import com.getcapacitor.Plugin

class PrinterServicePackage {
    fun getPlugins(): List<Class<out Plugin>> {
        return listOf(PrinterServicePlugin::class.java)
    }
}
