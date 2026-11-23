package com.orbitara.astrology.data

import kotlinx.serialization.Required
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

/** An ambiguous checkout survives process death and is only read for its original account. */
internal class QuestionCheckout(private val directory: File) {
    @Serializable
    data class Receipt(
        val owner: String,
        val productId: String,
        val previousBalance: Int,
        val previousTransactions: Set<String>,
        @Required val attempt: String = UUID.randomUUID().toString(),
    ) {
        fun newTransactions(transactions: Set<String>): Set<String> =
            transactions.filterTo(linkedSetOf()) {
                it.isNotBlank() && it.toByteArray(Charsets.UTF_8).size <= 256 && it !in previousTransactions
            }

        fun delivered(balance: Int, transactions: Set<String>, units: Int, confirmed: Boolean? = null): Boolean {
            if (units <= 0 || newTransactions(transactions).isEmpty()) return false
            return confirmed ?: (balance.toLong() >= previousBalance.toLong() + units)
        }
    }

    @Synchronized
    fun read(owner: String): Receipt? {
        val file = path(owner)
        if (!file.exists()) return null
        check(file.length() in 1..MAX_BYTES)
        return Json.decodeFromString<Receipt>(file.readText()).also {
            check(it.owner == owner && it.productId.isNotBlank() && it.previousBalance >= 0)
        }
    }

    @Synchronized
    fun begin(receipt: Receipt) {
        check(read(receipt.owner) == null)
        val data = Json.encodeToString(receipt).toByteArray()
        check(data.size <= MAX_BYTES)
        check(directory.isDirectory || directory.mkdirs())
        val staged = File.createTempFile("checkout-", ".tmp", directory)
        try {
            FileOutputStream(staged).use { out -> out.write(data); out.fd.sync() }
            check(staged.renameTo(path(receipt.owner)))
        } finally {
            staged.delete()
        }
    }

    @Synchronized
    fun finish(receipt: Receipt): Boolean =
        read(receipt.owner) == receipt && path(receipt.owner).delete()

    @Synchronized
    fun erase(owner: String) {
        path(owner).delete()
    }

    private fun path(owner: String): File {
        require(owner.isNotBlank())
        val hash = MessageDigest.getInstance("SHA-256").digest(owner.toByteArray())
            .joinToString("") { byte -> "%02x".format(byte) }
        return File(directory, "$hash.json")
    }

    companion object {
        const val FOLDER = "question_checkout"
        private const val MAX_BYTES = 1_048_576L
    }
}
