package android.content

// Stand-ins for the Android types mentioned by the reference Ask question schedule and
// invitation policies. The original abstract/interface API stays available to other tests.
abstract class Context {
    abstract fun getSharedPreferences(name: String, mode: Int): SharedPreferences
    open val applicationContext: Context get() = this
    companion object { const val MODE_PRIVATE = 0 }
}

interface SharedPreferences {
    fun getLong(key: String, defValue: Long): Long
    fun getInt(key: String, defValue: Int): Int = defValue
    fun getBoolean(key: String, defValue: Boolean): Boolean = defValue
    fun getString(key: String, defValue: String?): String? = defValue
    fun edit(): Editor
    interface Editor {
        fun putLong(key: String, value: Long): Editor
        fun putInt(key: String, value: Int): Editor = this
        fun putBoolean(key: String, value: Boolean): Editor = this
        fun putString(key: String, value: String?): Editor = this
        fun apply()
    }
}
