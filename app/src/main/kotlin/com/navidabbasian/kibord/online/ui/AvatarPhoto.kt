package com.navidabbasian.kibord.online.ui

import android.content.ContentResolver
import android.graphics.*
import androidx.exifinterface.media.ExifInterface
import androidx.core.graphics.createBitmap
import android.net.Uri
import android.os.Build
import com.navidabbasian.kibord.protocol.Avatar
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/** The system picker grants read access only to the selected item. Keep the working copy small. */
internal fun readAvatar(resolver: ContentResolver, uri: Uri): Bitmap {
    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
    if (Build.VERSION.SDK_INT >= 28) {
        val source = ImageDecoder.createSource(resolver,uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w=info.size.width
            val h=info.size.height
            val longest=max(w,h)
            if (longest>1536) decoder.setTargetSize(max(1,w*1536/longest),max(1,h*1536/longest))
            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    fun stream()=requireNotNull(resolver.openInputStream(uri))
    val options=BitmapFactory.Options().apply { inJustDecodeBounds=true }
    stream().use { BitmapFactory.decodeStream(it,null,options) }
    require(options.outWidth>0 && options.outHeight>0)
    while (max(options.outWidth,options.outHeight)/options.inSampleSize.coerceAtLeast(1)>1536)
        options.inSampleSize=options.inSampleSize.coerceAtLeast(1)*2
    options.inJustDecodeBounds=false
    val bitmap=stream().use { requireNotNull(BitmapFactory.decodeStream(it,null,options)) }
    val orientation=runCatching {
        stream().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION,1) }
    }.getOrDefault(1)
    val matrix=Matrix().apply {
        when(orientation) {
            2 -> setScale(-1f,1f)
            3 -> setRotate(180f)
            4 -> setScale(1f,-1f)
            5 -> { setRotate(90f); postScale(-1f,1f) }
            6 -> setRotate(90f)
            7 -> { setRotate(-90f); postScale(-1f,1f) }
            8 -> setRotate(-90f)
        }
    }
    return if(matrix.isIdentity) bitmap else Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matrix,true)
}

/** The preview and exported square share this source rectangle, independent of screen density and RTL. */
internal data class AvatarCrop(val zoom: Float=1f, val x: Float=0f, val y: Float=0f) {
    fun adjust(width:Int,height:Int,scale:Float,dx:Float,dy:Float):AvatarCrop {
        val z=scale.coerceIn(1f,5f)
        val side=min(width,height)/z
        val mx=(width-side)/2
        val my=(height-side)/2
        return AvatarCrop(z,(x-dx*side).coerceIn(-mx,mx),(y-dy*side).coerceIn(-my,my))
    }

    fun render(canvas: Canvas, bitmap:Bitmap, side:Float) {
        val span=min(bitmap.width,bitmap.height)/zoom
        val scale=side/span
        val matrix=Matrix().apply {
            setScale(scale,scale)
            postTranslate(side/2-(bitmap.width/2f+x)*scale, side/2-(bitmap.height/2f+y)*scale)
        }
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(bitmap,matrix,Paint(Paint.FILTER_BITMAP_FLAG))
    }

    fun jpeg(source: Bitmap):ByteArray {
        val result=createBitmap(Avatar.SIZE,Avatar.SIZE)
        return try {
            render(Canvas(result),source,Avatar.SIZE.toFloat())
            ByteArrayOutputStream().use {
                check(result.compress(Bitmap.CompressFormat.JPEG,90,it))
                it.toByteArray().also { bytes -> require(bytes.size<=Avatar.MAX_BYTES) }
            }
        } finally { result.recycle() }
    }
}
