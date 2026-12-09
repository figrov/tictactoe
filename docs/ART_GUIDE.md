# Art Guide — Карта-сага FEAT-04

## 1. Визуальная концепция

Карта-сага — это вертикальная казуальная карта с извилистой S-образной тропинкой, ведущей от стартовой точки к финальному домику. Дизайн сочетает игровую эстетику с дружелюбной атмосферой прохождения.

### Палитра цветов
- **Основной фон:** `#101820` (тёмно-синий, как в текущей теме)
- **Тропинка:** `#8B7355` (коричневый песок)
- **Трава:** `#228B22` (сочная зелёная трава)
- **Текущий узел:** `#FEE715` (жёлтый, как крестик X)
- **Пройденный узел:** `#4FC3F7` (голубой, как нолик O)
- **Закрытый узел:** `#555555` (серый)
- **Домик:** `#FF6B6B` (красный-кирпичный)
- **Сердечки:** `#FF1744` (красный)
- **Текст:** `#CFD8DC` (светло-серый)

## 2. Геометрия тропинки

Тропинка состоит из 7 узлов, расположенных вдоль S-образной кривой:

| Узел | X (% экрана) | Y (% экрана от низа) | Особенности |
|------|-------------|-------------------|-------------|
| 1    | 50%         | 15%               | Стартовый уровень |
| 2    | 30%         | 30%               | Первый поворот |
| 3    | 70%         | 45%               | Второй поворот |
| 4    | 20%         | 60%               | Третий поворот |
| 5    | 80%         | 75%               | Четвёртый поворот |
| 6    | 40%         | 90%               | Пятый поворот |
| 7    | 60%         | 98%               | Финальный домик |

## 3. Компоненты интерфейса

### HUD (верхняя панель)
- **Сердечки:** 3 иконки сердца рядом с цифрой жизней
- **Прогресс:** "0/7" справа от сердечек
- **Шрифт:** Inter Medium, 16sp для цифр

### Узел уровня
- **Размер:** 64dp × 64dp
- **Состояния:**
  - **Закрыт:** Серый круг с замком (иконка `lock`)
  - **Текущий:** Активный жёлтый круг с номером уровня и пульсирующей анимацией
  - **Пройден:** Голубой круг с галочкой (иконка `check`)
- **Номер уровня:** Белый текст внутри круга, 18sp

### Кнопка "Играть"
- **Размер:** 120dp × 48dp
- **Стиль:** Primary CTA с жёлтой заливкой
- **Текст:** "ИГРАТЬ", заглавными буквами, 16sp
- **Эффект:** Пружинное сжатие 0.96f при тапе

### Домик (финал)
- **Размер:** 80dp × 80dp
- **Стиль:** Красный домик с крышей и дымом
- **Анимация:** Праздничная мерцание при прохождении

## 4. Векторные ресурсы

### drawable/app/src/main/res/drawable/
- `heart.xml` — векторное сердце
- `lock.xml` — замок для закрытых уровней
- `check.xml` — галочка для пройденных уровней
- `house.xml` — финальный домик

### Пример heart.xml:
```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FF1744"
        android:pathData="M12,21.35l-1.45-1.32C5.4,15.36,2,12.28,2,8.5 C2,5.42,4.42,3,7.5,3c1.74,0,3.41,0.81,4.5,2.09C13.09,3.81,14.76,3,16.5,3 C19.58,3,22,5.42,22,8.5c0,3.78-3.4,6.86-8.55,11.54L12,21.35z"/>
</vector>
```

## 5. Композиция в Jetpack Compose

### Основной экран карты-саги
```kotlin
@Composable
fun SagaMapScreen(
    lives: Int,
    progress: Int,
    currentLevel: Int,
    onLevelClick: (Int) -> Unit,
    onPlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // HUD
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LivesDisplay(lives = lives)
            ProgressDisplay(progress = progress, total = 7)
        }
        
        // Карта-сага
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            // Рисуем тропинку
            drawPath(
                path = createSagaPath(),
                color = Color(0xFF8B7355),
                style = Fill
            )
            
            // Рисуем узлы
            sagaNodes.forEach { node ->
                drawSagaNode(node, currentLevel)
            }
        }
        
        // Кнопка "Играть"
        Button(
            onClick = onPlay,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 24.dp)
                .height(48.dp),
            enabled = lives > 0,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFEE715),
                contentColor = Color(0xFF101820)
            )
        ) {
            Text(
                text = "ИГРАТЬ",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp
            )
        }
    }
}
```

## 6. Микро-анимации

### Пульсация текущего узла
```kotlin
@Composable
fun PulsatingNode(
    level: Int,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.1f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    
    Box(
        modifier = Modifier
            .clickable { onClick() }
            .scale(scale)
    ) {
        // Узел уровня
    }
}
```

### Исчезновение сердечка при потере жизни
```kotlin
@Composable
fun Heart(
    isVisible: Boolean,
    onAnimationEnd: () -> Unit
) {
    val alpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(300),
        finishedListener = { if (!isVisible) onAnimationEnd() }
    )
    
    Icon(
        painter = painterResource(id = R.drawable.heart),
        contentDescription = "Жизнь",
        modifier = Modifier.alpha(alpha),
        tint = Color(0xFFFF1744)
    )
}
```

## 7. Доступность

### Семантика для TalkBack
```kotlin
Modifier.semantics {
    contentDescription = "Карта-сага: $lives жизней, прогресс $progress из 7 уровней"
}

// Для узлов уровня
Modifier.semantics {
    contentDescription = when {
        level < currentLevel -> "Уровень $level пройден"
        level == currentLevel -> "Текущий уровень $level"
        else -> "Уровень $level закрыт"
    }
}
```

### Контрастность
- Текст на тёмном фоне: `#CFD8DC` на `#101820` (контраст 7.2:1)
- Кнопки: жёлтый текст на тёмном фоне (контраст 9.1:1)

## 8. Фоновые ресурсы

### drawable/app/src/main/res/drawable-nodpi/
- `bg_saga_map.png` — фоновый слой карты-саги (ContentScale.Crop)

## 9. Сохранение фирменного стиля

- Используются те же цвета, что и в основной игре: жёлтый (#FEE715) для X, голубой (#4FC3F7) для O
- Сохраняется Material 3 дизайн с правильной типографикой
- Применяются те же принципы микро-анимаций и тактильной обратной связи