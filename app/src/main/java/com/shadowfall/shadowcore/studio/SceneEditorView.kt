package com.shadowfall.shadowcore.studio

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import com.shadowfall.shadowcore.levels.LevelDefinition
import kotlin.math.max
import kotlin.math.min

data class SceneObject(val type: String, var x: Float, var y: Float, var width: Float, var height: Float)

object SceneStore {
    private const val PREFS = "shadowforge_scenes"
    fun load(context: Context, projectId: String): MutableList<SceneObject> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(projectId, null)
        if (raw.isNullOrBlank()) return mutableListOf(
            SceneObject("PLAYER", 90f, 220f, 24f, 32f),
            SceneObject("PLATFORM", 40f, 280f, 220f, 18f),
            SceneObject("EXIT", 560f, 220f, 28f, 60f)
        )
        return runCatching {
            val a = JSONArray(raw)
            MutableList(a.length()) { i ->
                val o = a.getJSONObject(i)
                SceneObject(o.getString("type"), o.getDouble("x").toFloat(), o.getDouble("y").toFloat(),
                    o.getDouble("w").toFloat(), o.getDouble("h").toFloat())
            }
        }.getOrDefault(mutableListOf())
    }
    fun save(context: Context, projectId: String, objects: List<SceneObject>) {
        val a = JSONArray()
        objects.forEach { item ->
            a.put(JSONObject().apply {
                put("type", item.type); put("x", item.x); put("y", item.y); put("w", item.width); put("h", item.height)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(projectId, a.toString()).apply()
    }
}

class SceneEditorView(context: Context, private val project: StudioProject, private val onBack: () -> Unit, private val onPlay: (LevelDefinition) -> Unit) : LinearLayout(context) {
    private val objects = SceneStore.load(context, project.id)
    private var selectedTool = "PLATFORM"
    private val canvasView = SceneCanvas(context, objects) { selectedTool }
    private val status = TextView(context)
    init {
        orientation = VERTICAL
        setBackgroundColor(Color.rgb(8, 6, 17))
        val header = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        header.addView(Button(context).apply { text = "←"; setOnClickListener { onBack() } })
        header.addView(TextView(context).apply {
            text = "SCENE EDITOR  •  " + project.name; setTextColor(Color.WHITE); textSize = 14f
            setPadding(8, 8, 8, 8)
        }, LayoutParams(0, 52, 1f))
        header.addView(Button(context).apply {
            text = "PLAY"; setOnClickListener {
                runCatching { SceneLevelAdapter.toLevel(project, objects) }
                    .onSuccess { onPlay(it) }
                    .onFailure { status.text = it.message ?: "Scene cannot be played" }
            }
        })
        header.addView(Button(context).apply {
            text = "SAVE"; setOnClickListener {
                SceneStore.save(this@SceneEditorView.context, project.id, objects)
                status.text = "Scene saved • ${objects.size} objects"
            }
        })
        addView(header)
        val tools = HorizontalScrollView(context)
        val toolRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        listOf("SELECT", "PLAYER", "PLATFORM", "SPIKE", "ENEMY", "CHECKPOINT", "EXIT", "ERASE").forEach { tool ->
            toolRow.addView(Button(context).apply {
                text = tool; textSize = 10f; isAllCaps = false
                setOnClickListener { selectedTool = tool; status.text = "Tool: $tool" }
            })
        }
        tools.addView(toolRow)
        addView(tools)
        canvasView.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
        addView(canvasView)
        status.text = "Tap canvas to place objects • drag in SELECT to move"
        status.setTextColor(Color.rgb(205, 174, 235)); status.textSize = 12f
        status.setPadding(12, 10, 12, 10)
        addView(status)
    }
}

private class SceneCanvas(
    context: Context,
    private val objects: MutableList<SceneObject>,
    private val tool: () -> String
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var scale = 1f
    private var offsetX = 0f
    private var offsetY = 0f
    private var selected = -1
    private var lastX = 0f
    private var lastY = 0f
    private val colors = mapOf(
        "PLAYER" to Color.rgb(245, 225, 255),
        "PLATFORM" to Color.rgb(116, 81, 153),
        "SPIKE" to Color.rgb(220, 50, 75),
        "ENEMY" to Color.rgb(230, 91, 54),
        "CHECKPOINT" to Color.rgb(50, 210, 170),
        "EXIT" to Color.rgb(255, 190, 65)
    )
    private val detector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            scale = (scale * d.scaleFactor).coerceIn(.55f, 2.8f)
            invalidate()
            return true
        }
    })
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(13, 10, 25))
        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)
        paint.color = Color.rgb(31, 24, 48); paint.strokeWidth = 1f
        for (x in 0..800 step 32) canvas.drawLine(x.toFloat(), 0f, x.toFloat(), 520f, paint)
        for (y in 0..520 step 32) canvas.drawLine(0f, y.toFloat(), 800f, y.toFloat(), paint)
        objects.forEachIndexed { i, item ->
            paint.color = colors[item.type] ?: Color.WHITE
            val rect = RectF(item.x, item.y, item.x + item.width, item.y + item.height)
            if (item.type == "SPIKE") {
                val path = android.graphics.Path().apply {
                    moveTo(rect.left, rect.bottom); lineTo(rect.centerX(), rect.top); lineTo(rect.right, rect.bottom); close()
                }
                canvas.drawPath(path, paint)
            } else canvas.drawRoundRect(rect, 4f, 4f, paint)
            if (i == selected) {
                paint.color = Color.WHITE; paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f
                canvas.drawRect(rect, paint); paint.style = Paint.Style.FILL
            }
        }
        paint.color = Color.WHITE; paint.textSize = 12f
        canvas.drawText("SCENE GRID  •  800 x 520", 12f, 18f, paint)
        canvas.restore()
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        detector.onTouchEvent(event)
        val x = (event.x - offsetX) / scale
        val y = (event.y - offsetY) / scale
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x; lastY = event.y
                if (tool() == "SELECT" || tool() == "ERASE") {
                    selected = objects.indexOfLast { x >= it.x && x <= it.x + it.width && y >= it.y && y <= it.y + it.height }
                    if (tool() == "ERASE" && selected >= 0) { objects.removeAt(selected); selected = -1 }
                } else {
                    val size = when (tool()) { "PLAYER" -> 28f to 36f; "PLATFORM" -> 160f to 18f; "SPIKE" -> 36f to 28f; "ENEMY" -> 30f to 30f; "CHECKPOINT" -> 18f to 48f; "EXIT" -> 28f to 60f; else -> 24f to 24f }
                    objects.add(SceneObject(tool(), x, y, size.first, size.second))
                    selected = objects.lastIndex
                }
                invalidate(); return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount == 1 && tool() == "SELECT" && selected >= 0) {
                    objects[selected].x += (event.x - lastX) / scale
                    objects[selected].y += (event.y - lastY) / scale
                } else if (event.pointerCount == 1 && tool() == "SELECT" && selected < 0) {
                    offsetX += event.x - lastX; offsetY += event.y - lastY
                }
                lastX = event.x; lastY = event.y; invalidate(); return true
            }
            MotionEvent.ACTION_UP -> return true
        }
        return true
    }
}
