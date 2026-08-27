package com.orbitara.astrology.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.ui.graphics.vector.ImageVector

@Immutable
data class BottomNavItem(
    val label: String,
    val iconOutlined: ImageVector,
    val iconFilled: ImageVector,
    val index: Int,
)

val bottomNavItems = listOf(
    BottomNavItem("Home", Icons.Outlined.Home, Icons.Filled.Home, 0),
    BottomNavItem("Ask", Icons.Outlined.Star, Icons.Filled.Star, 1),
    BottomNavItem("Journal", Icons.Outlined.Book, Icons.Filled.Book, 2),
    BottomNavItem("Explore", Icons.Outlined.Search, Icons.Filled.Search, 3),
    BottomNavItem("Orba", Icons.Outlined.BlurOn, Icons.Filled.BlurOn, 4),
    BottomNavItem("Profile", Icons.Outlined.Person, Icons.Filled.Person, 5),
)

@Composable
fun BottomNavBar(
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Dissolve edge. Prevents scrolling content from colliding abruptly with the bottom bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, SystemDarkElevated),
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(SystemDarkElevated)
                .orbitaraGrain(alpha = 0.045f)
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            // iOS hairline top border
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(SeparatorOpaque)
                    .align(Alignment.TopCenter),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomNavItems.forEach { item ->
                    BottomNavItemView(
                        item = item,
                        isSelected = selectedIndex == item.index,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (selectedIndex != item.index) {
                                haptic.play(HapticFeedbackType.Selection)
                                onItemSelected(item.index)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavItemView(
    item: BottomNavItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = 0.7f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_nav_scale",
    )

    val iconTint by animateColorAsState(
        targetValue = if (isSelected) LabelPrimary else LabelSecondary,
        animationSpec = tween(180),
        label = "nav_icon_tint"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) LabelPrimary else LabelSecondary,
        animationSpec = tween(180),
        label = "nav_label_color"
    )

    Column(
        modifier = modifier
            .scale(scale)
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = item.label
            }
            .sizeIn(minHeight = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(26.dp),
        ) {
            Icon(
                imageVector = if (isSelected) item.iconFilled else item.iconOutlined,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 10.5.sp
        )
    }
}
