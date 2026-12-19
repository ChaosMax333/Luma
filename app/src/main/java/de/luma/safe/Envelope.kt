package de.luma.safe

import java.io.IOException
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class PasswordRequired : IOException()
class AuthenticationFailed : IOException()

internal object Envelope {
    private val plain = "LUMA1P".toByteArray()
    private val encrypted = "LUMA1E".toByteArray()

    fun pack(body: ByteArray, password: CharArray? = null): ByteArray {
        if (password == null) return plain + body.sha() + body
        require(password.size in 10..256)
        val header = encrypted + ByteArray(28).also(SecureRandom()::nextBytes)
        return header + cipher(header,password,Cipher.ENCRYPT_MODE).doFinal(body)
    }

    fun unpack(file: ByteArray, password: CharArray? = null): ByteArray {
        if (file.size < 39 || file.size > LIMIT + 128) throw IncompatibleBackup()
        val signature = file.copyOfRange(0,6)
        if (signature.contentEquals(encrypted)) {
            if (password == null) throw PasswordRequired()
            require(file.size > 50 && password.size in 1..256)
            try {
                return cipher(file.copyOfRange(0,34),password,Cipher.DECRYPT_MODE)
                    .doFinal(file,34,file.size-34)
            } catch (_: GeneralSecurityException) { throw AuthenticationFailed() }
        }
        if (!signature.contentEquals(plain) || password != null) throw IncompatibleBackup()
        val body = file.copyOfRange(38,file.size)
        require(MessageDigest.isEqual(file.copyOfRange(6,38),body.sha()))
        return body
    }

    private fun cipher(header: ByteArray, password: CharArray, mode: Int): Cipher {
        val spec = PBEKeySpec(password,header.copyOfRange(6,22),600_000,256)
        val key = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally { spec.clearPassword() }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode,SecretKeySpec(key,"AES"),GCMParameterSpec(128,header,22,12))
                updateAAD(header)
            }
        } finally { key.fill(0) }
    }
}
