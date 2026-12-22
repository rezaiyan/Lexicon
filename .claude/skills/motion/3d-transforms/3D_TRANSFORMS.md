# 3D Transforms & graphicsLayer

Deep reference for 3D rotation, perspective, card flips, and advanced `graphicsLayer` usage.

## graphicsLayer Fundamentals

`graphicsLayer` modifies the RenderNode **without triggering recomposition or relayout**. This makes it the most performant way to animate visual properties.

### Available properties

```kotlin
Modifier.graphicsLayer {
    // 2D transforms
    translationX = 0f           // horizontal offset (px)
    translationY = 0f           // vertical offset (px)
    scaleX = 1f                 // horizontal scale (1 = 100%)
    scaleY = 1f                 // vertical scale
    rotationZ = 0f              // rotation around Z axis (degrees, 2D rotation)

    // 3D transforms
    rotationX = 0f              // rotation around X axis (tilt forward/backward)
    rotationY = 0f              // rotation around Y axis (turn left/right, card flip)
    cameraDistance = 8f         // perspective depth (higher = less perspective)

    // Transform origin
    transformOrigin = TransformOrigin(0.5f, 0.5f)  // center by default
    // TransformOrigin(0f, 0f) = top-left
    // TransformOrigin(1f, 1f) = bottom-right
    // TransformOrigin(0.5f, 0f) = top-center

    // Visual
    alpha = 1f                  // opacity (0-1)
    shadowElevation = 0f        // shadow (px)
    ambientShadowColor = Color.Black
    spotShadowColor = Color.Black

    // Clipping
    clip = false                // clip content to shape
    shape = RectangleShape      // clip shape (RoundedCornerShape, CircleShape, etc.)
    renderEffect = null         // blur, color matrix, etc.
}
```

---

## Card Flip Animation

From `feature/study/src/commonMain/kotlin/feature/study/ui/components/FlashCard.kt` — a full 180-degree Y-axis rotation (excerpt):

```kotlin
private const val FlipDurationMs = 420

@Composable
fun FlashCard(
    word: Word,
    isFlipped: Boolean,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier,
    /* dragFeedbackY, ttsState, onSpeakClick, onEdit */
) {
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = FlipDurationMs, easing = FastOutSlowInEasing),
        label = "cardFlip"
    )
    val showingBack = rotation > 90f
    // Fades the face content in after the edge-on moment of the flip so text never appears mirrored.
    val faceAlpha = (kotlin.math.abs(rotation - 90f) / 90f).coerceIn(0f, 1f)

    Card(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density   // default is 8f * density
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onFlip)
                // Un-mirror the back face and fade content around the edge-on moment.
                .graphicsLayer {
                    rotationY = if (showingBack) 180f else 0f
                    alpha = faceAlpha
                },
        ) {
            if (showingBack) BackFace(word, /* ... */) else FrontFace(word, /* ... */)
        }
    }
}
```

### Key details:

1. **Camera distance** — `14f * density` gives natural perspective for the full-size review card (Compose default is `8f * density`). Scale with card size.
2. **Content switching at 90 degrees** — at exactly 90deg the card is edge-on (invisible). Switch content here (`showingBack = rotation > 90f`).
3. **Counter-rotate back content** — back face text would be mirrored without `rotationY = 180f` on the inner layer; `faceAlpha` hides the swap.
4. **Color transition** — animate card color at the flip midpoint for a polished feel:

```kotlin
val cardColor by animateColorAsState(
    targetValue = if (rotation > 90f) backColor else frontColor,
    animationSpec = tween(200),
    label = "flipColor"
)
```

---

## Camera Distance

Controls the strength of perspective distortion. Higher = flatter, lower = more dramatic.

```kotlin
graphicsLayer {
    rotationY = angle
    cameraDistance = distance
}
```

| Distance (× density) | Effect |
|---------------|--------|
| 4 | Extreme perspective — dramatic but can look warped |
| 8 | Default Compose value — moderate perspective |
| 12–14 | Recommended for card flips — natural feel (`FlashCard` uses 14) |
| 16 | Subtle perspective — good for large elements |
| 24+ | Nearly orthographic — minimal 3D feel |

**Rule:** scale camera distance with element size. Larger elements need more distance.

```kotlin
val distanceFactor = when {
    cardHeight < 200.dp -> 10f
    cardHeight < 400.dp -> 12f
    else -> 16f
}
// inside graphicsLayer { cameraDistance = distanceFactor * density }
```

---

## Transform Origin

Controls the pivot point for rotation and scaling:

```kotlin
// Rotate from top edge (door hinge effect)
graphicsLayer {
    rotationX = tilt
    transformOrigin = TransformOrigin(0.5f, 0f) // top center
}

// Scale from bottom-right corner
graphicsLayer {
    scaleX = scale
    scaleY = scale
    transformOrigin = TransformOrigin(1f, 1f) // bottom right
}

// Progress bar expanding from left
graphicsLayer {
    scaleX = progress
    transformOrigin = TransformOrigin(0f, 0.5f) // left center
}
```

Use the left-center origin when animating a bar such as `GradientProgressBar` (`design-system/.../components/AnimatedProgressBar.kt`) growing from its start edge.

---

## 3D Tilt Effects

### Tilt on press

```kotlin
@Composable
fun TiltOnPress(content: @Composable () -> Unit) {
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    val animatedTiltX by animateFloatAsState(tiltX, spring(stiffness = Spring.StiffnessMedium), label = "tiltX")
    val animatedTiltY by animateFloatAsState(tiltY, spring(stiffness = Spring.StiffnessMedium), label = "tiltY")

    Box(
        modifier = Modifier
            .graphicsLayer {
                rotationX = animatedTiltX
                rotationY = animatedTiltY
                cameraDistance = 12f * density
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        // Tilt toward touch point
                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        tiltY = ((offset.x - centerX) / centerX) * 8f   // max 8 degrees
                        tiltX = -((offset.y - centerY) / centerY) * 8f  // negative = tilt toward finger

                        tryAwaitRelease()
                        tiltX = 0f
                        tiltY = 0f
                    }
                )
            }
    ) {
        content()
    }
}
```

### Parallax tilt with device sensor

```kotlin
// Conceptual — actual sensor access requires platform APIs
@Composable
fun ParallaxCard(
    tiltX: Float, // from accelerometer, -1 to 1
    tiltY: Float,
    content: @Composable () -> Unit
) {
    val maxTilt = 6f // degrees

    Box(
        modifier = Modifier.graphicsLayer {
            rotationX = tiltX * maxTilt
            rotationY = tiltY * maxTilt
            cameraDistance = 16f * density
        }
    ) {
        content()
    }
}
```

---

## Layered 3D (Parallax Depth)

Create depth by moving layers at different rates:

```kotlin
@Composable
fun ParallaxLayers(offsetX: Float, offsetY: Float) {
    Box {
        // Background layer — moves least
        Image(
            modifier = Modifier.graphicsLayer {
                translationX = offsetX * 0.3f
                translationY = offsetY * 0.3f
            }
        )

        // Middle layer
        Content(
            modifier = Modifier.graphicsLayer {
                translationX = offsetX * 0.6f
                translationY = offsetY * 0.6f
            }
        )

        // Foreground layer — moves most
        Overlay(
            modifier = Modifier.graphicsLayer {
                translationX = offsetX * 1.0f
                translationY = offsetY * 1.0f
            }
        )
    }
}
```

---

## Combining Multiple Transforms

Order matters — transforms are applied in this order:
1. Scale
2. Rotation
3. Translation

```kotlin
graphicsLayer {
    // This creates a card that:
    // 1. Shrinks slightly
    // 2. Tilts
    // 3. Moves down
    scaleX = 0.95f
    scaleY = 0.95f
    rotationZ = 3f               // slight rotation
    translationY = 20f           // shift down
    alpha = 0.8f                 // slightly transparent
    shadowElevation = 8f         // cast shadow
}
```

### Stacking cards (deck effect)

```kotlin
items.forEachIndexed { index, item ->
    val depth = items.size - index

    Card(
        modifier = Modifier.graphicsLayer {
            translationY = depth * 8f        // stack offset
            scaleX = 1f - depth * 0.03f      // progressively smaller
            scaleY = 1f - depth * 0.03f
            alpha = 1f - depth * 0.15f       // progressively transparent
            rotationZ = depth * 1.5f         // slight fan
        }
    ) {
        ItemContent(item)
    }
}
```

---

## RenderEffect (Blur)

```kotlin
// Blur behind a scrim (Android 12+ / iOS)
Modifier.graphicsLayer {
    renderEffect = if (showBlur) {
        BlurEffect(
            radiusX = 10f,
            radiusY = 10f,
            edgeTreatment = TileMode.Decal
        )
    } else null
}
```

**Note:** `BlurEffect` may not be available on all KMP targets. Check platform support.

---

## Performance Rules

1. **graphicsLayer is the cheapest animation path** — it only modifies the RenderNode, no relayout
2. **Use lambda form** — `Modifier.graphicsLayer { }` not `Modifier.graphicsLayer(alpha = ...)`. The lambda form defers state reads to the draw phase.
3. **Combine related transforms in one graphicsLayer** — don't chain multiple `.graphicsLayer { }` calls
4. **Camera distance uses pixels** — always convert from dp: use the `density` property inside graphicsLayer, e.g. `cameraDistance = 14f * density` (as in `FlashCard.kt`)
5. **Avoid graphicsLayer on every LazyColumn item** — hundreds of separate RenderNodes can hurt scrolling. Only apply to items that are actively animating.

```kotlin
// GOOD — single graphicsLayer with all transforms
Modifier.graphicsLayer {
    alpha = animatedAlpha
    translationY = animatedOffset
    scaleX = animatedScale
    scaleY = animatedScale
}

// BAD — multiple graphicsLayer calls
Modifier
    .graphicsLayer { alpha = animatedAlpha }
    .graphicsLayer { translationY = animatedOffset }
    .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
```
