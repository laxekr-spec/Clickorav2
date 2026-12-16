package com.clickora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Фон с мягким цветным свечением от выбранной палитры. */
@Composable
fun ClickoraBackdrop(content: @Composable BoxScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(cs.background)
            .background(
                Brush.radialGradient(
                    colors = listOf(cs.primary.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(0f, 0f),
                    radius = 1400f,
                )
            ),
    ) {
        // Soft blurred light fields create depth behind translucent panels.
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset(x = (-92).dp, y = 34.dp)
                .size(250.dp)
                .background(
                    Brush.radialGradient(listOf(cs.primary.copy(alpha = 0.30f), Color.Transparent)),
                    RoundedCornerShape(50),
                )
                .blur(48.dp),
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 86.dp, y = (-90).dp)
                .size(280.dp)
                .background(
                    Brush.radialGradient(listOf(cs.secondary.copy(alpha = 0.22f), Color.Transparent)),
                    RoundedCornerShape(50),
                )
                .blur(54.dp),
        )
        content()
    }
}

/** Заголовок в стиле iOS с учётом статус-бара. */
@Composable
fun LargeTitle(title: String, subtitle: String? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        subtitle?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Группа строк в скруглённой карточке. */
@Composable
fun IosSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        header?.let {
            Text(
                it.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
            )
        }
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                .border(0.5.dp, MaterialTheme.colorScheme.outline, shape),
            content = content,
        )
    }
}

@Composable
fun IosRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let {
            Icon(it, contentDescription = null, tint = cs.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

/** Сегментированный переключатель (вместо кнопок-таблеток на экране сценария). */
@Composable
fun <T> IosSegmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cs.surfaceVariant)
            .padding(3.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) cs.surface else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) cs.onSurface else cs.onSurfaceVariant,
                )
            }
        }
    }
}
