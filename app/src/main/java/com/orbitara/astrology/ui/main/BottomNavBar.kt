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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
// Use standard material icons for now, but we will make them look iOS-ish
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
import androidx.compose.ui.graphics.vector.ImageVector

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
    BottomNavItem("Profile", Icons.Outlined.Person, Icons.Filled.Person, 4),
)


@Composable
fun BottomNavBar(
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()

    // The bar used to paint `glassmorphicBackground(tint = SystemDarkElevated.copy(alpha = 0.85f))`
    // and call the result translucent glass. It is not glass: glassmorphicBackground does not blur
    // what is drawn behind it — its own source comment says so — it only lays a tint over it. At
    // 0.85 alpha the scrolling page stayed legible *through* the bar, so the weekday labels of the
    // Weekly Energy Graph rendered on top of the tab labels and the bar read as broken. iOS gets
    // away with a translucent tab bar because UIKit blurs the backdrop; without that blur,
    // translucency is just two layers of text fighting each other.
    //
    // So the bar surface is opaque, and the layering is restored honestly with a short gradient
    // above it: content fades out as it approaches the bar instead of sliding under it intact.
    Column(modifier = modifier.fillMaxWidth()) {
        // Dissolve edge. Not decoration — this is what stops content colliding with the labels.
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
                    .padding(top = 6.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                bottomNavItems.forEach { item ->
                    BottomNavItemView(
                        item = item,
                        isSelected = selectedIndex == item.index,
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
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = 0.7f, // slightly tighter bounce
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_nav_scale",
    )

    // Smooth color transitions — avoids the jarring snap between selected/unselected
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
        modifier = Modifier
            .scale(scale)
            // A tab is a tab, and TalkBack should say so. Without the role it announces as
            // an unlabelled button; without selected it never says which one is current,
            // which makes the bar unusable non-visually — you cannot tell where you are.
            // The whole column carries one merged label so it reads as "Home, tab, selected"
            // rather than announcing the icon and the text as two separate nodes.
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = item.label
            }
            // 48dp is the documented minimum touch target. The row previously relied on
            // whatever height the icon plus label happened to occupy, which came out under
            // 44dp — small enough to miss, and the miss lands on a neighbouring tab.
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                imageVector = if (isSelected) item.iconFilled else item.iconOutlined,
                // Null, because the merged semantics above already name this tab. Left in
                // place it is announced a second time: "Home, tab, selected. Home."
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            // 11sp from the type scale rather than a hardcoded 10sp. The override was below
            // the smallest size iOS uses for a tab label and, being a literal, ignored the
            // reader's font-size setting entirely — the one setting a user with poor
            // eyesight has already told the system about.
        )

    }
}
