package org.swarmos.presentation.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.swarmos.domain.model.Peer
import org.swarmos.presentation.components.SwarmCard
import org.swarmos.presentation.components.MetricStatCard
import org.swarmos.presentation.components.PulseIndicator
import org.swarmos.presentation.components.SwarmBadge
import org.swarmos.presentation.theme.swarmColors
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interactive Real-Time Canvas Mesh Topology Visualizer.
 * Renders coordinator in center with orbiting worker nodes, animated wireless packet pulses,
 * and tap-to-inspect node telemetry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClusterTopologyScreen(
    coordinatorAlias: String,
    peers: List<Peer>,
    transportLabel: String = "Nearby Connections",
    onBackClick: () -> Unit
) {
    var selectedPeer by remember { mutableStateOf<Peer?>(null) }

    // Particle animation along wireless links
    val infiniteTransition = rememberInfiniteTransition(label = "topology_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val successColor = MaterialTheme.swarmColors.statusSucceeded
    val runningColor = MaterialTheme.swarmColors.statusRunning
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val totalInFlight = peers.sumOf { it.inFlightCount }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Cluster Topology",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SwarmBadge(
                            text = "${peers.size + 1} NODES",
                            color = primaryColor
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Summary Stat Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricStatCard(
                    title = "Cluster Size",
                    value = "${peers.size + 1}",
                    unit = "devices",
                    accentColor = primaryColor,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = "In-Flight Leases",
                    value = "$totalInFlight",
                    unit = "active",
                    accentColor = if (totalInFlight > 0) runningColor else successColor,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Canvas Graph Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(8.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(peers) {
                            detectTapGestures { tapOffset ->
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = (size.width.coerceAtMost(size.height) / 2f) * 0.65f
                                val hitRadiusPx = 32.dp.toPx()
                                var tappedPeer: Peer? = null

                                // Check if user tapped a worker node
                                peers.forEachIndexed { index, peer ->
                                    val angle = (2.0 * Math.PI * index / peers.size.coerceAtLeast(1)) - (Math.PI / 2.0)
                                    val nodeX = center.x + radius * cos(angle).toFloat()
                                    val nodeY = center.y + radius * sin(angle).toFloat()
                                    val dist = sqrt((tapOffset.x - nodeX) * (tapOffset.x - nodeX) + (tapOffset.y - nodeY) * (tapOffset.y - nodeY))
                                    if (dist <= hitRadiusPx) {
                                        tappedPeer = peer
                                    }
                                }
                                selectedPeer = tappedPeer
                            }
                        }
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val orbitRadius = (size.width.coerceAtMost(size.height) / 2f) * 0.65f

                    // Draw Orbit Ring
                    drawCircle(
                        color = outlineColor,
                        radius = orbitRadius,
                        center = center,
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f))
                        )
                    )

                    // Draw Links and Pulses to Worker Nodes
                    peers.forEachIndexed { index, peer ->
                        val angle = (2.0 * Math.PI * index / peers.size.coerceAtLeast(1)) - (Math.PI / 2.0)
                        val workerX = center.x + orbitRadius * cos(angle).toFloat()
                        val workerY = center.y + orbitRadius * sin(angle).toFloat()
                        val workerPos = Offset(workerX, workerY)

                        // Link Line
                        val isSelected = peer == selectedPeer
                        drawLine(
                            color = if (isSelected) primaryColor else outlineColor,
                            start = center,
                            end = workerPos,
                            strokeWidth = if (isSelected) 3.dp.toPx() else 1.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Traveling Wireless Packet Particle
                        val pulseX = center.x + (workerPos.x - center.x) * pulseProgress
                        val pulseY = center.y + (workerPos.y - center.y) * pulseProgress
                        drawCircle(
                            color = if (peer.inFlightCount > 0) runningColor else primaryColor.copy(alpha = 0.8f),
                            radius = if (peer.inFlightCount > 0) 5.dp.toPx() else 3.5.dp.toPx(),
                            center = Offset(pulseX, pulseY)
                        )

                        // Worker Node Outer Ring
                        val nodeColor = if (peer.inFlightCount > 0) runningColor else secondaryColor
                        drawCircle(
                            color = nodeColor.copy(alpha = 0.2f),
                            radius = 26.dp.toPx(),
                            center = workerPos
                        )
                        drawCircle(
                            color = nodeColor,
                            radius = 18.dp.toPx(),
                            center = workerPos
                        )
                    }

                    // Draw Coordinator Center Node
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.25f),
                        radius = 36.dp.toPx(),
                        center = center
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = 26.dp.toPx(),
                        center = center
                    )
                }

                // Center Coordinator Overlay Label
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 70.dp)
                    ) {
                        Text(
                            text = coordinatorAlias,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        SwarmBadge(text = "COORDINATOR", color = primaryColor)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Selected Node Telemetry Card
            if (selectedPeer != null) {
                val peer = selectedPeer!!
                SwarmCard(
                    borderColor = primaryColor.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(secondaryColor.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhoneAndroid,
                                    contentDescription = null,
                                    tint = secondaryColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = peer.alias,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ID: ${peer.peerId.take(16)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        SwarmBadge(
                            text = if (peer.inFlightCount > 0) "PROCESSING" else "IDLE",
                            color = if (peer.inFlightCount > 0) runningColor else successColor
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Lease Slots: ${peer.inFlightCount}/${peer.maxInFlightTasks}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Transport: $transportLabel",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Tap any worker node on the topology ring to inspect real-time lease metrics and telemetry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
