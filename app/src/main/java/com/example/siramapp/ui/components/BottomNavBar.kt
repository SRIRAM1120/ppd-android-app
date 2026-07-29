package com.example.siramapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.siramapp.ui.theme.*

@Composable
fun BottomNavBar(
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = DarkBackground,
    dividerColor: Color = CardBorder,
    selectedColor: Color = TealPrimary,
    unselectedColor: Color = TextSecondary
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
    ) {
        HorizontalDivider(color = dividerColor, thickness = 1.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavBarItem(
                icon = { HomeIcon(color = if (selectedIndex == 0) selectedColor else unselectedColor) },
                isSelected = selectedIndex == 0,
                onClick = { onTabSelected(0) },
                selectedColor = selectedColor,
                modifier = Modifier.weight(1f)
            )

            NavBarItem(
                icon = { CloudIcon(color = if (selectedIndex == 1) selectedColor else unselectedColor) },
                isSelected = selectedIndex == 1,
                onClick = { onTabSelected(1) },
                selectedColor = selectedColor,
                modifier = Modifier.weight(1f)
            )

            NavBarItem(
                icon = { BarChartIcon(color = if (selectedIndex == 2) selectedColor else unselectedColor) },
                isSelected = selectedIndex == 2,
                onClick = { onTabSelected(2) },
                selectedColor = selectedColor,
                modifier = Modifier.weight(1f)
            )

            NavBarItem(
                icon = { BarChartStatsIcon(color = if (selectedIndex == 3) selectedColor else unselectedColor) },
                isSelected = selectedIndex == 3,
                onClick = { onTabSelected(3) },
                selectedColor = selectedColor,
                modifier = Modifier.weight(1f)
            )

            NavBarItem(
                icon = { ProfileIcon(color = if (selectedIndex == 4) selectedColor else unselectedColor) },
                isSelected = selectedIndex == 4,
                onClick = { onTabSelected(4) },
                selectedColor = selectedColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NavBarItem(
    icon: @Composable () -> Unit,
    isSelected: Boolean,
    onClick: () -> Unit,
    selectedColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon()
        
        Spacer(modifier = Modifier.height(4.dp))
        
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(selectedColor)
            )
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
