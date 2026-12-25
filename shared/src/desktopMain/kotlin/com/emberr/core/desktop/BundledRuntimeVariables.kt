// Lists environment variables of the packaged app that stop other programs from starting properly.
package com.emberr.core.desktop

internal val BundledRuntimeVariablesThatBreakOtherApps = listOf(
    "LD_LIBRARY_PATH",
    "LD_PRELOAD",
    "DYLD_LIBRARY_PATH",
    "GTK_PATH",
    "GTK_DATA_PREFIX",
    "GTK_EXE_PREFIX",
    "GTK_IM_MODULE_FILE",
    "GIO_MODULE_DIR",
    "GDK_PIXBUF_MODULE_FILE",
    "GSETTINGS_SCHEMA_DIR",
    "JAVA_HOME",
    "_JAVA_OPTIONS"
)
