package com.personalcontrol.center.feature.lumihome

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class HealthPermissionsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            text = "O Lumi Home solicita acesso a passos, frequência cardíaca e sono para exibir o resumo do perfil Paulo. Os resumos ficam armazenados neste dispositivo."
            textSize = 18f
            setPadding(32, 48, 32, 32)
        })
    }
}
