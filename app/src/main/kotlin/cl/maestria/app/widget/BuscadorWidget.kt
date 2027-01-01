package cl.maestria.app.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import cl.maestria.app.BuscadorActivity
import cl.maestria.app.R

/** "Buscador": una barra que abre el buscador rápido. */
class BuscadorWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
        TemaWidget {
            Box(GlanceModifier.fillMaxSize().appWidgetBackground(), contentAlignment = Alignment.Center) {
                Row(
                    GlanceModifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(ImageProvider(R.drawable.fondo_buscador))
                        .clickable(actionStartActivity(BuscadorActivity.intent(context)))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        ImageProvider(R.drawable.ic_buscar),
                        contentDescription = null,
                        modifier = GlanceModifier.size(24.dp),
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                    )
                    Spacer(GlanceModifier.width(12.dp))
                    Texto(context.getString(R.string.buscador_pista), color = GlanceTheme.colors.onSurfaceVariant)
                }
            }
        }
    }
}

class BuscadorWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = BuscadorWidget()
}
