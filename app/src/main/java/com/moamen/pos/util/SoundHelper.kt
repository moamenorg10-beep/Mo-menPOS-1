package com.moamen.pos.util

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * مساعد تشغيل المؤثرات الصوتية لنقطة البيع وقراءة الباركود واضافة المنتجات.
 */
object SoundHelper {
    private var toneGenerator: ToneGenerator? = null

    init {
        initToneGenerator()
    }

    private const val TAG = "SoundHelper"

    private fun initToneGenerator() {
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
        } catch (e: IllegalArgumentException) {
            AppLog.e(TAG, "Invalid ToneGenerator configuration", e)
        } catch (e: IllegalStateException) {
            AppLog.e(TAG, "Error initializing ToneGenerator", e)
        }
    }

    /**
     * صوت قراءة الباركود المميز (نغمة الماسح الضوئي)
     */
    fun playBarcodeBeep() {
        try {
            if (toneGenerator == null) {
                initToneGenerator()
            }
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
        } catch (e: IllegalArgumentException) {
            AppLog.e(TAG, "Invalid barcode beep request", e)
        } catch (e: IllegalStateException) {
            AppLog.e(TAG, "Failed to play barcode beep", e)
        }
    }

    /**
     * صوت إضافة منتج إلى السلة
     */
    fun playAddToCartBeep() {
        try {
            if (toneGenerator == null) {
                initToneGenerator()
            }
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 100)
        } catch (e: IllegalArgumentException) {
            AppLog.e("SoundHelper", "Invalid add-to-cart beep request", e)
        } catch (e: IllegalStateException) {
            AppLog.e("SoundHelper", "Failed to play add to cart beep", e)
        }
    }

    /**
     * صوت نجاح العملية أو مطابقة الباركود
     */
    fun playSuccessBeep() {
        try {
            if (toneGenerator == null) {
                initToneGenerator()
            }
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 120)
        } catch (e: IllegalArgumentException) {
            AppLog.e("SoundHelper", "Invalid success beep request", e)
        } catch (e: IllegalStateException) {
            AppLog.e("SoundHelper", "Failed to play success beep", e)
        }
    }

    /**
     * صوت خطأ في الباركود أو عدم العثور على المنتج
     */
    fun playErrorBeep() {
        try {
            if (toneGenerator == null) {
                initToneGenerator()
            }
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_NACK, 200)
        } catch (e: IllegalArgumentException) {
            AppLog.e("SoundHelper", "Invalid error beep request", e)
        } catch (e: IllegalStateException) {
            AppLog.e("SoundHelper", "Failed to play error beep", e)
        }
    }

    /**
     * نغمة وصول صنف جديد للمطبخ (شاشة التحضير)
     */
    fun playKitchenNewOrderBeep() {
        try {
            if (toneGenerator == null) {
                initToneGenerator()
            }
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, 300)
        } catch (e: IllegalArgumentException) {
            AppLog.e(TAG, "Invalid kitchen new-order beep request", e)
        } catch (e: IllegalStateException) {
            AppLog.e(TAG, "Failed to play kitchen new-order beep", e)
        }
    }

    /**
     * نغمة جهاز طلب في المطبخ (تنبيه الكاشير)
     */
    fun playKitchenReadyBeep() {
        try {
            if (toneGenerator == null) {
                initToneGenerator()
            }
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_PROMPT, 400)
        } catch (e: IllegalArgumentException) {
            AppLog.e(TAG, "Invalid kitchen ready beep request", e)
        } catch (e: IllegalStateException) {
            AppLog.e(TAG, "Failed to play kitchen ready beep", e)
        }
    }
}
