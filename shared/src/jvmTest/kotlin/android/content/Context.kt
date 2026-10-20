package android.content

// Stand-ins for the two Android types the reference copy of AskQuestionBank.kt mentions in
// AskPromptSchedule (not part of the shared module). They only need to compile.

abstract class Context {
    abstract fun getSharedPreferences(name: String, mode: Int): SharedPreferences

    companion object {
        const val MODE_PRIVATE = 0
    }
}

interface SharedPreferences {
    fun getLong(key: String, defValue: Long): Long
    fun edit(): Editor

    interface Editor {
        fun putLong(key: String, value: Long): Editor
        fun apply()
    }
}
