package com.appsync.app.shizuku

import android.os.Binder
import android.os.IBinder
import android.os.IInterface
import android.os.Parcel
import android.os.ParcelFileDescriptor

/**
 * Hand-written Binder interface (what an .aidl file would generate), so the build
 * does not need the aidl tool.
 *
 * install(): installs one .apk or one split-app .zip. Returns "" on success, otherwise an error message.
 * destroy(): reserved transaction id 16777114, used by Shizuku to stop the service.
 */
interface IInstallService : IInterface {
    fun destroy()
    fun install(file: ParcelFileDescriptor, fileName: String, showAsPlayStore: Boolean): String

    abstract class Stub : Binder(), IInstallService {
        init {
            attachInterface(this, DESCRIPTOR)
        }

        override fun asBinder(): IBinder = this

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            when (code) {
                IBinder.INTERFACE_TRANSACTION -> {
                    reply?.writeString(DESCRIPTOR)
                    return true
                }
                TRANSACTION_DESTROY -> {
                    reply?.writeNoException()
                    destroy()
                    return true
                }
                TRANSACTION_INSTALL -> {
                    data.enforceInterface(DESCRIPTOR)
                    val file = if (data.readInt() != 0) ParcelFileDescriptor.CREATOR.createFromParcel(data) else null
                    val name = data.readString().orEmpty()
                    val showAsPlayStore = data.readInt() != 0
                    val result = if (file == null) "No file received" else install(file, name, showAsPlayStore)
                    reply?.writeNoException()
                    reply?.writeString(result)
                    return true
                }
            }
            return super.onTransact(code, data, reply, flags)
        }

        companion object {
            fun asInterface(binder: IBinder?): IInstallService? {
                if (binder == null) return null
                val local = binder.queryLocalInterface(DESCRIPTOR)
                return if (local is IInstallService) local else IInstallServiceProxy(binder)
            }
        }
    }
}

internal const val DESCRIPTOR = "com.appsync.app.shizuku.IInstallService"
internal const val TRANSACTION_INSTALL = IBinder.FIRST_CALL_TRANSACTION
internal const val TRANSACTION_DESTROY = 16777114

/** Client side: turns method calls into Binder transactions. */
private class IInstallServiceProxy(private val remote: IBinder) : IInstallService {
    override fun asBinder(): IBinder = remote

    override fun destroy() {
        val data = Parcel.obtain()
        try {
            remote.transact(TRANSACTION_DESTROY, data, null, IBinder.FLAG_ONEWAY)
        } finally {
            data.recycle()
        }
    }

    override fun install(file: ParcelFileDescriptor, fileName: String, showAsPlayStore: Boolean): String {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(DESCRIPTOR)
            data.writeInt(1)
            file.writeToParcel(data, 0)
            data.writeString(fileName)
            data.writeInt(if (showAsPlayStore) 1 else 0)
            remote.transact(TRANSACTION_INSTALL, data, reply, 0)
            reply.readException()
            return reply.readString().orEmpty()
        } finally {
            reply.recycle()
            data.recycle()
        }
    }
}
