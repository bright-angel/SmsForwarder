package com.example.smsforwarder.util

/** 转发与日志中的手机号脱敏：13800138000 -> 138****8000 */
object Privacy {

    private val MOBILE = Regex("(?<!\\d)1[3-9]\\d{9}(?!\\d)")
    private val LANDLINE = Regex("(?<!\\d)0\\d{2,3}-?\\d{7,8}(?!\\d)")

    fun maskNumber(value: String): String = when {
        value.isBlank() -> value
        value.length >= 7 -> value.take(3) + "****" + value.takeLast(4)
        else -> "****"
    }

    fun maskText(text: String): String =
        MOBILE.replace(text) { maskNumber(it.value) }
            .let { LANDLINE.replace(it) { m -> maskNumber(m.value.replace("-", "")) } }
}
