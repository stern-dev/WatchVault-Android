package com.example.widget

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.data.firestore.EpisodeAdvanceResult
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.MediaRepository
import com.example.model.MediaBucket
import com.example.notifications.ReleaseNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class WatchVaultWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode = SizeMode.Responsive(
        setOf(SMALL_SIZE, MEDIUM_SIZE, LARGE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            // Read revision key so Glance recomposes cleanly whenever state updates
            val revision = prefs[WidgetSnapshotStore.KEY_WIDGET_REVISION] ?: 0
            val snapshot = WidgetSnapshotStore.load(context)
            val size = androidx.glance.LocalSize.current
            val maxItems = when {
                size.height >= LARGE_SIZE.height -> 2
                size.height >= MEDIUM_SIZE.height -> 1
                else -> 1
            }
            val maxUpcoming = when {
                size.height >= LARGE_SIZE.height -> 3
                size.height >= MEDIUM_SIZE.height -> 2
                else -> 1
            }
            WatchVaultWidgetContent(
                snapshot = snapshot,
                maxItems = maxItems,
                maxUpcoming = maxUpcoming,
                revision = revision
            )
        }
    }

    companion object {
        private val SMALL_SIZE = DpSize(180.dp, 100.dp)
        private val MEDIUM_SIZE = DpSize(250.dp, 150.dp)
        private val LARGE_SIZE = DpSize(260.dp, 220.dp)
    }
}

@Composable
private fun WatchVaultWidgetContent(
    snapshot: WidgetSnapshot,
    maxItems: Int,
    maxUpcoming: Int,
    revision: Int
) {
    val bgDeep = ColorProvider(Color(0xFF0B0D14))
    val cardSurface = ColorProvider(Color(0xFF171B2B))
    val upcomingSurface = ColorProvider(Color(0xFF131B2E))
    val crimson = ColorProvider(Color(0xFFE50914))
    val indigo = ColorProvider(Color(0xFF4F46E5))
    val emerald = ColorProvider(Color(0xFF10B981))
    val amber = ColorProvider(Color(0xFFF59E0B))
    val textPrimary = ColorProvider(Color(0xFFF8FAFC))
    val textSecondary = ColorProvider(Color(0xFFA5B4FC))
    val textMuted = ColorProvider(Color(0xFF94A3B8))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgDeep)
            .cornerRadius(20.dp)
            .padding(12.dp)
    ) {
        // Header Row (tapping opens WatchVault)
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(actionStartActivity<MainActivity>())
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "WatchVault",
                style = TextStyle(
                    color = textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = "• Watching",
                style = TextStyle(
                    color = crimson,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (snapshot.waitingUpdateCount > 0) {
                Box(
                    modifier = GlanceModifier
                        .background(indigo)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${snapshot.waitingUpdateCount} new",
                        style = TextStyle(
                            color = textPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            } else if (revision < 0) {
                // Keeps revision parameter explicitly referenced
                Spacer(modifier = GlanceModifier.width(1.dp))
            }
        }

        if (!snapshot.isSignedIn) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(cardSurface)
                    .cornerRadius(14.dp)
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tap to sign in and sync your WatchVault",
                    style = TextStyle(color = textMuted, fontSize = 12.sp)
                )
            }
        } else if (snapshot.watchingItems.isEmpty() && snapshot.upcomingReleases.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(cardSurface)
                    .cornerRadius(14.dp)
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Nothing in Watching or upcoming. Tap to search TMDB.",
                    style = TextStyle(color = textMuted, fontSize = 12.sp)
                )
            }
        } else {
            val visibleItems = snapshot.watchingItems.take(maxItems)
            val visibleUpcoming = snapshot.upcomingReleases.take(maxUpcoming)
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Top
            ) {
                visibleItems.forEachIndexed { idx, entry ->
                    if (idx > 0) {
                        Spacer(modifier = GlanceModifier.height(6.dp))
                    }
                    WidgetWatchRow(
                        entry = entry,
                        cardSurface = cardSurface,
                        crimson = crimson,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary
                    )
                }

                if (visibleUpcoming.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.height(if (visibleItems.isNotEmpty()) 8.dp else 0.dp))
                    if (maxUpcoming >= 2) {
                        Text(
                            text = "UPCOMING AIR DATES",
                            style = TextStyle(
                                color = textMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = GlanceModifier.padding(bottom = 4.dp, start = 2.dp)
                        )
                        visibleUpcoming.forEachIndexed { idx, up ->
                            if (idx > 0) {
                                Spacer(modifier = GlanceModifier.height(4.dp))
                            }
                            WidgetUpcomingRow(
                                entry = up,
                                surface = upcomingSurface,
                                amber = amber,
                                emerald = emerald,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                        }
                    } else {
                        // Small widget compact next-airing pill
                        val next = visibleUpcoming.first()
                        WidgetUpcomingRow(
                            entry = next,
                            surface = upcomingSurface,
                            amber = amber,
                            emerald = emerald,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetUpcomingRow(
    entry: WidgetUpcomingReleaseEntry,
    surface: ColorProvider,
    amber: ColorProvider,
    emerald: ColorProvider,
    textPrimary: ColorProvider,
    textSecondary: ColorProvider
) {
    val badgeColor = when (entry.countdownLabel) {
        "Today" -> amber
        "Tomorrow" -> emerald
        else -> textSecondary
    }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(surface)
            .cornerRadius(10.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (entry.isArmed) "● " else "",
            style = TextStyle(color = emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        )
        Text(
            text = entry.title,
            maxLines = 1,
            style = TextStyle(
                color = textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            ),
            modifier = GlanceModifier.defaultWeight()
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = entry.countdownLabel,
            maxLines = 1,
            style = TextStyle(
                color = badgeColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun WidgetWatchRow(
    entry: WidgetWatchEntry,
    cardSurface: ColorProvider,
    crimson: ColorProvider,
    textPrimary: ColorProvider,
    textSecondary: ColorProvider
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(cardSurface)
            .cornerRadius(14.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = entry.title,
                maxLines = 1,
                style = TextStyle(
                    color = textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = entry.progressLabel,
                maxLines = 1,
                style = TextStyle(
                    color = textSecondary,
                    fontSize = 11.sp
                )
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        Box(
            modifier = GlanceModifier
                .background(crimson)
                .cornerRadius(10.dp)
                .clickable(
                    actionRunCallback<IncrementEpisodeAction>(
                        actionParametersOf(IncrementEpisodeAction.KEY_ITEM_ID to entry.id)
                    )
                )
                .padding(horizontal = 11.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (entry.mediaType == "movie") "Done" else "+1 Ep",
                style = TextStyle(
                    color = textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

class IncrementEpisodeAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val itemId = parameters[KEY_ITEM_ID] ?: return
        val user = Firebase.auth.currentUser ?: return
        val uid = user.uid

        try {
            val db = FirestoreInstanceProvider.get(context)
            val repo = MediaRepository(db)
            val allItems = repo.fetchMediaItemsOnce(uid).getOrNull() ?: return
            val target = allItems.firstOrNull { it.id == itemId } ?: return

            if (target.mediaType == "movie") {
                val maxOrder = allItems.mapNotNull { it.watchedOrder }.maxOrNull() ?: 0
                repo.moveToBucket(
                    userId = uid,
                    item = target,
                    targetBucket = MediaBucket.WATCHED,
                    nextWatchedOrder = maxOrder + 1
                )
            } else {
                val result = repo.incrementEpisode(uid, target).getOrNull()
                if (result is EpisodeAdvanceResult.SeasonFinishedPrompt) {
                    val isReturning = result.item.seriesStatus.equals("Returning Series", ignoreCase = true) ||
                        result.item.seriesStatus.equals("In Production", ignoreCase = true)
                    val maxOrder = allItems.mapNotNull { it.watchedOrder }.maxOrNull() ?: 0
                    repo.moveToBucket(
                        userId = uid,
                        item = result.item,
                        targetBucket = if (isReturning) MediaBucket.WAITING else MediaBucket.WATCHED,
                        nextWatchedOrder = maxOrder + 1
                    )
                }
            }

            val updatedItems = repo.fetchMediaItemsOnce(uid).getOrElse { allItems }
            WidgetSnapshotStore.syncFromItemsAndRefresh(context, updatedItems)
            ReleaseNotificationHelper.ensureChannel(context)
        } catch (e: Exception) {
            Log.w(TAG, "Widget +1 Ep failed", e)
        }
    }

    companion object {
        private const val TAG = "IncrementEpAction"
        val KEY_ITEM_ID = ActionParameters.Key<String>("item_id")
    }
}
