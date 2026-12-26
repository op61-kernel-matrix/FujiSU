package com.fujisu.manager.ui.component

import androidx.compose.material.icons.materialIcon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser

/**
 * Original FujiSU outline icon set.
 *
 * Every glyph here is hand-authored for FujiSU (24dp grid, 2dp round stroke)
 * so the app carries its own iconography instead of reusing stock Material
 * glyphs one-to-one.
 */
object FujiIcons {

    private val stroke = SolidColor(Color.Black)

    private fun path(str: String) = PathParser().parsePathString(str).toNodes()

    /** Console window with a gear inside - Manager version. */
    val ManagerVersion: ImageVector by lazy {
        materialIcon(name = "FujiManagerVersion") {
            addPath(
                pathData = path(
                    "M3.5,4.5 L20.5,4.5 L20.5,19.5 L3.5,19.5 Z M3.5,8.3 L20.5,8.3 " +
                    "M12,11.2 A3.1,3.1 0 1 1 12,17.4 A3.1,3.1 0 1 1 12,11.2 " +
                    "M12,11.2 L12,9.6 M12,17.4 L12,19 M15.1,14.3 L16.7,14.3 M8.9,14.3 L7.3,14.3 " +
                    "M14.2,12.1 L15.3,11 M9.8,12.1 L8.7,11 M14.2,16.5 L15.3,17.6 M9.8,16.5 L8.7,17.6"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Microchip with pins - Kernel version. */
    val Kernel: ImageVector by lazy {
        materialIcon(name = "FujiKernel") {
            addPath(
                pathData = path(
                    "M7,7 L17,7 L17,17 L7,17 Z M10.2,10.2 L13.8,10.2 L13.8,13.8 L10.2,13.8 Z " +
                    "M9,7 L9,4.5 M12,7 L12,4.5 M15,7 L15,4.5 M9,17 L9,19.5 M12,17 L12,19.5 M15,17 L15,19.5 " +
                    "M7,9 L4.5,9 M7,12 L4.5,12 M7,15 L4.5,15 M17,9 L19.5,9 M17,12 L19.5,12 M17,15 L19.5,15"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Handset outline - Device model. */
    val DeviceModel: ImageVector by lazy {
        materialIcon(name = "FujiDeviceModel") {
            addPath(
                pathData = path("M8,3.5 L16,3.5 L16,20.5 L8,20.5 Z M10.8,5.7 L13.2,5.7 M10.8,18.3 L13.2,18.3"),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Anchor - Hook mode. */
    val HookMode: ImageVector by lazy {
        materialIcon(name = "FujiHookMode") {
            addPath(
                pathData = path(
                    "M12,3.6 A1.9,1.9 0 1 1 12,7.4 A1.9,1.9 0 1 1 12,3.6 " +
                    "M12,7.4 L12,18.2 M8.6,11 L15.4,11 M5.6,13 A7,7 0 0 0 18.4,13"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Four-pane grid - Metamodule status. */
    val Metamodule: ImageVector by lazy {
        materialIcon(name = "FujiMetamodule") {
            addPath(
                pathData = path("M4.5,4.5 L19.5,4.5 L19.5,19.5 L4.5,19.5 Z M12,4.5 L12,19.5 M4.5,12 L19.5,12"),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Light bulb - SuSFS support. */
    val SuSFS: ImageVector by lazy {
        materialIcon(name = "FujiSuSFS") {
            addPath(
                pathData = path(
                    "M12,3.4 A6.4,6.4 0 1 1 12,16.2 A6.4,6.4 0 1 1 12,3.4 " +
                    "M9.9,15.6 L9.9,18 L14.1,18 L14.1,15.6 M10.4,20.4 L13.6,20.4"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Syringe at 45 degrees - Zygisk injection. */
    val Zygisk: ImageVector by lazy {
        materialIcon(name = "FujiZygisk") {
            addPath(
                pathData = path(
                    "M7.4,16.6 L9.2,14.8 M9.2,14.8 L13,11 L14.2,12.2 L10.4,16 Z " +
                    "M14.2,12.2 L16.4,10 M15.6,9.2 L17.2,10.8"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Little robot head - Android version. */
    val AndroidVersion: ImageVector by lazy {
        materialIcon(name = "FujiAndroid") {
            addPath(
                pathData = path(
                    "M9.7,6.7 L8.3,4.3 M14.3,6.7 L15.7,4.3 " +
                    "M6,12.4 A6.3,6.3 0 0 1 18,12.4 L18,14.8 L16.3,17.4 L7.7,17.4 L6,14.8 Z " +
                    "M9.8,11.3 L9.8,13.4 M14.2,11.3 L14.2,13.4"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Curly braces - ABI list. */
    val AbiList: ImageVector by lazy {
        materialIcon(name = "FujiAbiList") {
            addPath(
                pathData = path(
                    "M10.5,3.8 Q7.6,3.8 7.6,6.6 Q7.6,9.2 5.2,9.9 Q7.6,10.6 7.6,13.2 Q7.6,16.2 10.5,16.2 " +
                    "M13.5,3.8 Q16.4,3.8 16.4,6.6 Q16.4,9.2 18.8,9.9 Q16.4,10.6 16.4,13.2 Q16.4,16.2 13.5,16.2"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Shield with a check - SELinux status. */
    val SELinux: ImageVector by lazy {
        materialIcon(name = "FujiSELinux") {
            addPath(
                pathData = path(
                    "M12,3.6 L18.8,6 L18.8,11.6 Q18.8,16.4 12,20.4 Q5.2,16.4 5.2,11.6 L5.2,6 Z " +
                    "M8.9,11.6 L11.1,13.8 L15.3,9.3"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Funnel - Seccomp filter. */
    val Seccomp: ImageVector by lazy {
        materialIcon(name = "FujiSeccomp") {
            addPath(
                pathData = path("M4,5 L20,5 L13.5,11.5 L13.5,18.2 L10.5,19.9 L10.5,11.5 Z"),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Circular arrow with a clock hand - Check for updates. */
    val CheckUpdates: ImageVector by lazy {
        materialIcon(name = "FujiCheckUpdates") {
            addPath(
                pathData = path("M12,5 A7,7 0 1 1 5,12 M6.3,15 L5,12 L3.7,15 M12,9 L12,12.4 L14.3,13.5"),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Padlock with keyhole - App lock. */
    val AppLock: ImageVector by lazy {
        materialIcon(name = "FujiAppLock") {
            addPath(
                pathData = path("M9,10.6 A3,3 0 0 1 15,10.6 M7,10.6 L17,10.6 L17,19.6 L7,19.6 Z M12,14.4 L12,16.6"),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Artist palette with a thumb hole - Customization. */
    val Customize: ImageVector by lazy {
        materialIcon(name = "FujiCustomize") {
            addPath(
                pathData = path(
                    "M12,4 A8,8 0 1 1 12,20 A8,8 0 1 1 12,4 " +
                    "M9.6,12.5 A2.1,2.1 0 1 1 9.6,16.7 A2.1,2.1 0 1 1 9.6,12.5"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Document with log lines - Export logs. */
    val ExportLogs: ImageVector by lazy {
        materialIcon(name = "FujiExportLogs") {
            addPath(
                pathData = path(
                    "M6,4 L15,4 L18,7 L18,20 L6,20 Z M15,4 L15,7 L18,7 " +
                    "M9,10 L15,10 M9,13 L15,13 M9,16 L13,16"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Circled "i" - About. */
    val About: ImageVector by lazy {
        materialIcon(name = "FujiAbout") {
            addPath(
                pathData = path(
                    "M12,4 A8,8 0 1 1 12,20 A8,8 0 1 1 12,4 " +
                    "M12,6.9 A0.9,0.9 0 1 1 12,8.7 A0.9,0.9 0 1 1 12,6.9 M12,10.8 L12,16.2"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Folder with a download arrow - select an image and patch it. */
    val InstallFile: ImageVector by lazy {
        materialIcon(name = "FujiInstallFile") {
            addPath(
                pathData = path(
                    "M3.5,6.5 L9.4,6.5 L11.2,8.8 L20.5,8.8 L20.5,18.5 L3.5,18.5 Z " +
                    "M12,10.8 L12,15.4 M9.8,13.4 L12,15.6 L14.2,13.4"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Lightning bolt - direct install. */
    val DirectFlash: ImageVector by lazy {
        materialIcon(name = "FujiDirectFlash") {
            addPath(
                pathData = path(
                    "M13.2,3 L6.2,13 L10.6,13 L9.9,21 L17.8,10.6 L13.2,10.6 Z"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Stacked slots with a swap arrow - install to the inactive slot. */
    val InactiveSlot: ImageVector by lazy {
        materialIcon(name = "FujiInactiveSlot") {
            addPath(
                pathData = path(
                    "M4,5 L15,5 L15,10 L4,10 Z M9,14 L20,14 L20,19 L9,19 Z " +
                    "M17.6,7.5 L20.6,7.5 M19,5.6 L20.6,7.5 L19,9.4 " +
                    "M6.4,16.5 L3.4,16.5 M5,18.4 L3.4,16.5 L5,14.6"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Archive box with a bolt inside - AnyKernel3 zip. */
    val Ak3Zip: ImageVector by lazy {
        materialIcon(name = "FujiAk3Zip") {
            addPath(
                pathData = path(
                    "M5.5,4.5 L18.5,4.5 L18.5,19.5 L5.5,19.5 Z " +
                    "M12.8,7.6 L9.2,12.4 L11.7,12.4 L11,16.4 L14.8,11.6 L12.2,11.6 Z"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Rocket - load the FujiSU kernel module into the running kernel. */
    val LateLoad: ImageVector by lazy {
        materialIcon(name = "FujiLateLoad") {
            addPath(
                pathData = path(
                    "M12,3.4 C14.6,6.2 15.4,9.4 14.6,12.6 L9.4,12.6 C8.6,9.4 9.4,6.2 12,3.4 Z " +
                    "M12,7.6 m-1.3,0 a1.3,1.3 0 1 0 2.6,0 a1.3,1.3 0 1 0 -2.6,0 " +
                    "M9.4,12.6 L7.2,15.2 L9.8,14.9 M14.6,12.6 L16.8,15.2 L14.2,14.9 " +
                    "M10.6,14.9 L11.2,18.4 L12,16.9 L12.8,18.4 L13.4,14.9"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Shield with a check - SUSFS guard module. */
    val SusfsShield: ImageVector by lazy {
        materialIcon(name = "FujiSusfsShield") {
            addPath(
                pathData = path(
                    "M12,3.5 L18.5,6 L18.5,11.5 C18.5,15.6 15.8,18.6 12,20.5 C8.2,18.6 5.5,15.6 5.5,11.5 L5.5,6 Z " +
                    "M9,11.6 L11.2,13.9 L15.2,9.4"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Price tag - detected KMI chip. */
    val KmiTag: ImageVector by lazy {
        materialIcon(name = "FujiKmiTag") {
            addPath(
                pathData = path(
                    "M3.5,4 L9.6,4 L20,14.4 L14.4,20 L4,9.6 L4,4 Z " +
                    "M8,8 m-1.2,0 a1.2,1.2 0 1 0 2.4,0 a1.2,1.2 0 1 0 -2.4,0"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }

    /** Arrow into an open tray - download firmware image. */
    val Download: ImageVector by lazy {
        materialIcon(name = "FujiDownload") {
            addPath(
                pathData = path(
                    "M12,4 L12,14 M7.5,9.8 L12,14.3 L16.5,9.8 " +
                    "M4.5,16.3 L4.5,19.5 L19.5,19.5 L19.5,16.3"
                ),
                fill = null,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }
}
