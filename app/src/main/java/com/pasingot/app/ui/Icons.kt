package com.pasingot.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun icon(path: String): ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).addPath(addPathNodes(path), fill = SolidColor(Color.Black)).build()

object Icons {
    val Home by lazy { icon("M10,20v-6h4v6h5v-8h3L12,3 2,12h3v8z") }
    val Train by lazy { icon("M20.57,14.86L22,13.43 20.57,12 17,15.57 8.43,7 12,3.43 10.57,2 9.14,3.43 7.71,2 5.57,4.14 4.14,2.71 2.71,4.14l1.43,1.43L2,7.71l1.43,1.43L2,10.57 3.43,12 7,8.43 15.57,17 12,20.57 13.43,22l1.43,-1.43L16.29,22l2.14,-2.14 1.43,1.43 1.43,-1.43 -1.43,-1.43L22,16.29z") }
    val Food by lazy { icon("M11,9L9,9L9,2L7,2v7L5,9L5,2L3,2v7c0,2.12 1.66,3.84 3.75,3.97L6.75,22h2.5v-9.03C11.34,12.84 13,11.12 13,9L13,2h-2v7zM16,6v8h2.5v8L21,22L21,2c-2.76,0 -5,2.24 -5,4z") }
    val Chart by lazy { icon("M3.5,18.49l6,-6.01 4,4L22,6.92l-1.41,-1.41 -7.09,7.97 -4,-4L2,16.99z") }
    val Person by lazy { icon("M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z") }
    val Play by lazy { icon("M8,5v14l11,-7z") }
    val Pause by lazy { icon("M6,19h4V5H6v14zM14,5v14h4V5h-4z") }
    val Next by lazy { icon("M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z") }
    val Previous by lazy { icon("M6,6h2v12H6zM9.5,12l8.5,6V6z") }
    val Close by lazy { icon("M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z") }
    val Check by lazy { icon("M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z") }
    val Back by lazy { icon("M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z") }
    val Add by lazy { icon("M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z") }
    val Swap by lazy { icon("M6.99,11L3,15l3.99,4v-3H14v-2H6.99v-3zM21,9l-3.99,-4v3H10v2h7.01v3L21,9z") }
    val Drop by lazy { icon("M12,2c-5.33,4.55 -8,8.48 -8,11.8 0,4.98 3.8,8.2 8,8.2s8,-3.22 8,-8.2c0,-3.32 -2.67,-7.25 -8,-11.8z") }
    val Left by lazy { icon("M15.41,7.41L14,6l-6,6 6,6 1.41,-1.41L10.83,12z") }
    val Right by lazy { icon("M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z") }
    val Sound by lazy { icon("M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02z") }
    val Mute by lazy { icon("M3,9v6h4l5,5V4L7,9H3zM20.5,9.9L19.1,8.5 17.25,10.35 15.4,8.5 14,9.9 15.85,11.75 14,13.6 15.4,15 17.25,13.15 19.1,15 20.5,13.6 18.65,11.75z") }
}
