package com.juanca.wheremycar

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.juanca.wheremycar.databinding.ActivityHelpBinding
import com.juanca.wheremycar.ui.padForSystemBars

/**
 * Pantalla de ayuda: qué hace cada botón y campo de cada ventana, con
 * ejemplos de uso paso a paso.
 */
class HelpActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHelpBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHelpBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars() // target 35+: borde a borde obligatorio
        binding.tvHelp.text = getString(R.string.help_text)

        // v0.4.1: política de privacidad alcanzable DENTRO de la app (obligatorio
        // para la declaración de ubicación en segundo plano, Help 9799150). El texto
        // lleva la URL y autoLink la vuelve clicable; el click explícito cubre el
        // caso de TextView sin movimiento de links (y da el mismo resultado).
        val privacyUrl = getString(R.string.privacy_policy_url)
        binding.tvPrivacy.text = getString(R.string.privacy_policy_title) + ": " + privacyUrl
        binding.tvPrivacy.setOnClickListener { openPrivacy(privacyUrl) }
    }

    private fun openPrivacy(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
