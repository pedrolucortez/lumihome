package com.personalcontrol.center.core.common

import android.app.Activity
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent

/** Recebe a autorização de administrador do aparelho, usada só para bloquear a tela. */
class ScreenLockAdminReceiver : DeviceAdminReceiver()

/** Bloqueia o aparelho e apaga a tela de verdade, mesmo carregando. Exige autorização única do usuário. */
object ScreenLocker {
    private fun admin(context: Context) = ComponentName(context, ScreenLockAdminReceiver::class.java)

    private fun manager(context: Context) = context.getSystemService(DevicePolicyManager::class.java)

    fun isEnabled(context: Context): Boolean = manager(context)?.isAdminActive(admin(context)) == true

    /** Retorna falso quando falta a autorização ou o sistema recusa o bloqueio. */
    fun lock(context: Context): Boolean =
        isEnabled(context) && runCatching { manager(context).lockNow() }.isSuccess

    /** O Android só aceita este pedido a partir de uma Activity, na mesma tarefa. */
    fun requestEnable(context: Context): Boolean {
        val activity = context.findActivity() ?: return false
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin(context))
            .putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "O Lumi Home usa esta permissão apenas para bloquear e apagar a tela quando você toca no widget.",
            )
        return runCatching { activity.startActivity(intent) }.isSuccess
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
