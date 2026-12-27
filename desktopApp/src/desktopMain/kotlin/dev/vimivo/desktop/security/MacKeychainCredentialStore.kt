package dev.vimivo.desktop.security

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import java.nio.charset.StandardCharsets

/**
 * macOS Keychain Services credential storage via JNA (`Security.framework`).
 *
 * Uses documented generic-password Keychain C APIs without shelling out to `security`.
 */
internal class MacKeychainCredentialStore(
    private val serviceName: String = DEFAULT_SERVICE,
) : SecureCredentialStore {

    @Suppress("FunctionNaming")
    private interface SecurityLibrary : Library {
        @Suppress("LongParameterList")
        fun SecKeychainAddGenericPassword(
            keychain: Pointer?,
            serviceNameLength: Int,
            serviceName: ByteArray,
            accountNameLength: Int,
            accountName: ByteArray,
            passwordLength: Int,
            passwordData: ByteArray,
            itemRef: PointerByReference?,
        ): Int

        @Suppress("LongParameterList")
        fun SecKeychainFindGenericPassword(
            keychainOrArray: Pointer?,
            serviceNameLength: Int,
            serviceName: ByteArray,
            accountNameLength: Int,
            accountName: ByteArray,
            passwordLength: IntByReference?,
            passwordData: PointerByReference?,
            itemRef: PointerByReference?,
        ): Int

        fun SecKeychainItemModifyAttributesAndData(
            itemRef: Pointer,
            attrList: Pointer?,
            length: Int,
            data: ByteArray,
        ): Int

        fun SecKeychainItemDelete(itemRef: Pointer): Int
        fun SecKeychainItemFreeContent(attrList: Pointer?, data: Pointer?): Int
    }

    @Suppress("FunctionNaming")
    private interface CoreFoundationLibrary : Library {
        fun CFRelease(cf: Pointer?)
    }

    private val security: SecurityLibrary by lazy {
        Native.load("Security", SecurityLibrary::class.java)
    }

    private val coreFoundation: CoreFoundationLibrary by lazy {
        Native.load("CoreFoundation", CoreFoundationLibrary::class.java)
    }

    override fun saveSecret(key: String, secret: CharArray): Result<Unit> = runCatching {
        val serviceBytes = serviceName.toByteArray(StandardCharsets.UTF_8)
        val accountBytes = key.toByteArray(StandardCharsets.UTF_8)
        val secretBytes = String(secret).toByteArray(StandardCharsets.UTF_8)
        try {
            val itemRef = PointerByReference()
            val findStatus = security.SecKeychainFindGenericPassword(
                keychainOrArray = null,
                serviceNameLength = serviceBytes.size,
                serviceName = serviceBytes,
                accountNameLength = accountBytes.size,
                accountName = accountBytes,
                passwordLength = null,
                passwordData = null,
                itemRef = itemRef,
            )
            if (findStatus == ERR_SEC_SUCCESS && itemRef.value != null) {
                try {
                    val modStatus = security.SecKeychainItemModifyAttributesAndData(
                        itemRef = itemRef.value,
                        attrList = null,
                        length = secretBytes.size,
                        data = secretBytes,
                    )
                    check(modStatus == ERR_SEC_SUCCESS) { "Keychain modify failed ($modStatus)" }
                } finally {
                    coreFoundation.CFRelease(itemRef.value)
                }
            } else {
                val addStatus = security.SecKeychainAddGenericPassword(
                    keychain = null,
                    serviceNameLength = serviceBytes.size,
                    serviceName = serviceBytes,
                    accountNameLength = accountBytes.size,
                    accountName = accountBytes,
                    passwordLength = secretBytes.size,
                    passwordData = secretBytes,
                    itemRef = null,
                )
                check(addStatus == ERR_SEC_SUCCESS) { "Keychain save failed ($addStatus)" }
            }
        } finally {
            secretBytes.fill(0)
        }
    }

    override fun getSecret(key: String): Result<CharArray?> = runCatching {
        val serviceBytes = serviceName.toByteArray(StandardCharsets.UTF_8)
        val accountBytes = key.toByteArray(StandardCharsets.UTF_8)
        val lengthRef = IntByReference()
        val dataRef = PointerByReference()
        val status = security.SecKeychainFindGenericPassword(
            keychainOrArray = null,
            serviceNameLength = serviceBytes.size,
            serviceName = serviceBytes,
            accountNameLength = accountBytes.size,
            accountName = accountBytes,
            passwordLength = lengthRef,
            passwordData = dataRef,
            itemRef = null,
        )
        when (status) {
            ERR_SEC_ITEM_NOT_FOUND -> null
            ERR_SEC_SUCCESS -> {
                val ptr = dataRef.value ?: return@runCatching null
                try {
                    val len = lengthRef.value
                    if (len <= 0) return@runCatching CharArray(0)
                    val bytes = ptr.getByteArray(0, len)
                    try {
                        String(bytes, StandardCharsets.UTF_8).toCharArray()
                    } finally {
                        bytes.fill(0)
                    }
                } finally {
                    security.SecKeychainItemFreeContent(null, ptr)
                }
            }
            else -> error("Keychain read failed ($status)")
        }
    }

    override fun deleteSecret(key: String): Result<Unit> = runCatching {
        val serviceBytes = serviceName.toByteArray(StandardCharsets.UTF_8)
        val accountBytes = key.toByteArray(StandardCharsets.UTF_8)
        val itemRef = PointerByReference()
        val findStatus = security.SecKeychainFindGenericPassword(
            keychainOrArray = null,
            serviceNameLength = serviceBytes.size,
            serviceName = serviceBytes,
            accountNameLength = accountBytes.size,
            accountName = accountBytes,
            passwordLength = null,
            passwordData = null,
            itemRef = itemRef,
        )
        if (findStatus == ERR_SEC_ITEM_NOT_FOUND) return@runCatching
        check(findStatus == ERR_SEC_SUCCESS && itemRef.value != null) { "Keychain lookup failed ($findStatus)" }
        try {
            val delStatus = security.SecKeychainItemDelete(itemRef.value)
            check(delStatus == ERR_SEC_SUCCESS) { "Keychain delete failed ($delStatus)" }
        } finally {
            coreFoundation.CFRelease(itemRef.value)
        }
    }

    private companion object {
        const val DEFAULT_SERVICE = "dev.vimivo.desktop"
        const val ERR_SEC_SUCCESS = 0
        const val ERR_SEC_ITEM_NOT_FOUND = -25300
    }
}
