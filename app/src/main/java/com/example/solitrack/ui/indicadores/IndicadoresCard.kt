package com.example.solitrack.ui.indicadores

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.solitrack.data.model.Indicador
import java.text.NumberFormat
import java.util.Locale

// Tarjeta del menú con los indicadores del día (API externa mindicador.cl)
@Composable
fun IndicadoresCard(
    viewModel: IndicadoresViewModel = viewModel(factory = IndicadoresViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Indicadores del día",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = viewModel::cargar, enabled = !state.cargando) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Actualizar indicadores")
                }
            }

            // AnimatedContent: cambia con un fundido entre cargando, error y datos
            AnimatedContent(targetState = state, label = "indicadores") { s ->
                when {
                    s.cargando -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Consultando mindicador.cl…", style = MaterialTheme.typography.bodyMedium)
                    }

                    s.error != null -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text(s.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }

                    else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        s.indicadores.forEach { FilaIndicador(it) }
                        Text(
                            "Fuente: mindicador.cl (API pública)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaIndicador(indicador: Indicador) {
    val pesos = NumberFormat.getCurrencyInstance(Locale("es", "CL"))
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(indicador.nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            pesos.format(indicador.valor),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
