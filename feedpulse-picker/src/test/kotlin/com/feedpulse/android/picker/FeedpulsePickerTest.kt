package com.feedpulse.android.picker

import android.app.Activity
import android.os.SystemClock
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import android.widget.FrameLayout
import com.facebook.react.views.debuggingoverlay.DebuggingOverlay

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FeedpulsePickerTest {
    private val results = ArrayList<PickResult>()
    private var clicked = false

    private fun launch(build: (Activity, LinearLayout) -> Unit): Activity {
        val c = Robolectric.buildActivity(Activity::class.java).create()
        val a = c.get()
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        build(a, col)
        a.setContentView(col, ViewGroup.LayoutParams(600, 1000))
        c.start().resume().visible()
        ShadowLooper.idleMainLooper()
        return a
    }

    private fun LinearLayout.add(v: View, h: Int = 100): View {
        addView(v, LinearLayout.LayoutParams(500, h)); return v
    }

    private fun pick(a: Activity, o: PickerOptions = PickerOptions()) =
        Feedpulse.pickTarget(a, o) { results.add(it) }

    private fun overlayOf(a: Activity): View {
        val d = a.window.decorView as ViewGroup
        return d.getChildAt(d.childCount - 1)
    }

    private fun tapCenter(a: Activity, v: View) {
        val loc = IntArray(2); v.getLocationOnScreen(loc)
        val x = loc[0] + v.width / 2f; val y = loc[1] + v.height / 2f
        val o = overlayOf(a); val t = SystemClock.uptimeMillis()
        o.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        o.dispatchTouchEvent(MotionEvent.obtain(t, t + 10, MotionEvent.ACTION_UP, x, y, 0))
    }

    private fun selected() = (results.single() as PickResult.Selected).target

    private fun assertValid(t: FeedpulseTarget) =
        assertEquals(emptyList<String>(), TargetSchema.violations(t.toMap()))

    private fun webViewPath(url: String): String? {
        val act = Robolectric.buildActivity(Activity::class.java).create().get()
        val web = android.webkit.WebView(act).apply { loadUrl(url) }
        // WebView は内側を辿らないので、root に渡せばヒットテスト（layout）に依存せず解決できる。
        return ViewTargetResolver.resolve(web, 0, 0, null, emptyList(), "s", 80)!!.path
    }

    @Test fun resolver_id_is_cut_to_128_chars() {
        val act = Robolectric.buildActivity(Activity::class.java).create().get()
        val resolver = object : ViewHitResolver {
            override fun resolve(view: View, screenX: Int, screenY: Int) =
                listOf(HitElement("a".repeat(129), FeedpulseRect(0.0, 0.0, 1.0, 1.0), null, "Custom"))
        }
        val t = ViewTargetResolver.resolve(View(act), 0, 0, null, listOf(resolver), "s", 80)!!
        assertEquals("a".repeat(128), t.id)
        assertValid(t)
    }

    @Test fun webview_path_keeps_plain_url_without_userinfo() {
        assertEquals("WebView[https://example.com/p]", webViewPath("https://example.com/p"))
    }

    @Test fun webview_path_drops_userinfo() {
        val p = webViewPath("https://user:password@example.com/p")!!
        assertEquals("WebView[https://example.com/p]", p)
    }

    @Test fun webview_path_drops_username_only_userinfo() {
        assertEquals("WebView[https://example.com/]", webViewPath("https://token@example.com/"))
    }

    @Test fun webview_path_drops_userinfo_query_and_fragment_together() {
        val p = webViewPath("https://user:password@example.com:8443/a?k=v#frag")!!
        assertEquals("WebView[https://example.com:8443/a]", p)
    }

    @Test fun view_auto_capture_uses_class_resource_name_text_and_rect() {
        lateinit var btn: View
        val a = launch { act, col ->
            btn = col.add(Button(act).apply { id = 0x7f0b0001; text = "  Pay\nnow  " })
            btn.setOnClickListener { clicked = true }
        }
        pick(a, PickerOptions(screenName = "Checkout"))
        tapCenter(a, btn)
        val t = selected()
        assertEquals("Checkout", t.screen)
        assertNull(t.id)
        assertEquals("Pay now", t.label)
        assertTrue(t.path!!.endsWith("Button"))
        assertEquals(500.0, t.rect!!.w, 0.0)
        assertEquals("android", t.platform)
        assertFalse("overlay must swallow the tap", clicked)
        assertValid(t)
    }

    @Test fun label_is_truncated_to_first_n_chars() {
        lateinit var tv: View
        val a = launch { act, col -> tv = col.add(TextView(act).apply { text = "abcdefghij" }) }
        pick(a, PickerOptions(labelMaxChars = 4))
        tapCenter(a, tv)
        assertEquals("abcd", selected().label)
    }

    @Test fun edit_text_value_is_never_captured() {
        lateinit var et: View
        val a = launch { act, col -> et = col.add(EditText(act).apply { setText("secret-value"); hint = "hint-text" }) }
        pick(a); tapCenter(a, et)
        val t = selected()
        assertNull(t.label)
        assertFalse(t.toJson().contains("secret-value"))
        assertFalse(t.toJson().contains("hint-text"))
    }

    @Test fun password_input_text_is_never_captured() {
        lateinit var pw: View
        val a = launch { act, col ->
            pw = col.add(EditText(act).apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                setText("hunter2")
                contentDescription = "Password field"
            })
        }
        pick(a); tapCenter(a, pw)
        val t = selected()
        assertEquals("Password field", t.label) // 開発者が付けた contentDescription のみ
        assertFalse(t.toJson().contains("hunter2"))
    }

    @Test fun explicit_id_beats_auto_capture_even_on_ancestor() {
        lateinit var inner: View
        val a = launch { act, col ->
            val card = LinearLayout(act).apply { feedpulseId("checkout.card") }
            inner = Button(act).apply { id = 0x7f0b0002; text = "Pay" }
            card.addView(inner, LinearLayout.LayoutParams(400, 80))
            col.add(card, 200)
        }
        pick(a); tapCenter(a, inner)
        val t = selected()
        assertEquals("checkout.card", t.id)
        assertEquals(500.0, t.rect!!.w, 0.0) // 選ばれたのは card
        assertTrue(t.path!!.endsWith("LinearLayout"))
        assertValid(t)
    }

    @Test fun innermost_explicit_id_wins() {
        lateinit var inner: View
        val a = launch { act, col ->
            val card = LinearLayout(act).apply { feedpulseId("outer") }
            inner = Button(act).apply { feedpulseId("inner") }
            card.addView(inner, LinearLayout.LayoutParams(400, 80))
            col.add(card, 200)
        }
        pick(a); tapCenter(a, inner)
        assertEquals("inner", selected().id)
    }

    @Test fun secure_window_is_unavailable_and_adds_no_overlay() {
        val a = launch { act, col ->
            act.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            col.add(Button(act))
        }
        val before = (a.window.decorView as ViewGroup).childCount
        val h = pick(a)
        assertEquals(PickResult.Unavailable(PickResult.Reason.SECURE_WINDOW), results.single())
        assertFalse(h.isActive)
        assertEquals(before, (a.window.decorView as ViewGroup).childCount)
    }

    @Test fun cancel_removes_overlay_and_calls_back_once() {
        val a = launch { act, col -> col.add(Button(act)) }
        val before = (a.window.decorView as ViewGroup).childCount
        val h = pick(a)
        assertTrue(h.isActive)
        h.cancel(); h.cancel()
        assertEquals(listOf<PickResult>(PickResult.Cancelled), results)
        assertEquals(before, (a.window.decorView as ViewGroup).childCount)
    }

    @Test fun second_pick_cancels_the_first() {
        val a = launch { act, col -> col.add(Button(act)) }
        pick(a); pick(a)
        assertEquals(listOf<PickResult>(PickResult.Cancelled), results)
    }

    @Test fun invisible_views_are_skipped() {
        lateinit var shown: View
        val a = launch { act, col ->
            shown = col.add(Button(act).apply { text = "shown" })
            (col.add(Button(act).apply { text = "gone"; feedpulseId("hidden") }) as View).visibility = View.GONE
        }
        pick(a); tapCenter(a, shown)
        assertEquals("shown", selected().label)
    }

    @Test fun elevation_and_translation_z_override_child_order() {
        lateinit var front: View
        val a = launch { act, col ->
            val stack = FrameLayout(act)
            front = View(act).apply { feedpulseId("front"); elevation = 4f; translationZ = 2f }
            stack.addView(front, FrameLayout.LayoutParams(300, 80))
            stack.addView(View(act).apply { feedpulseId("back"); elevation = 5f }, FrameLayout.LayoutParams(300, 80))
            col.add(stack, 100)
        }
        pick(a); tapCenter(a, front)
        assertEquals("front", selected().id)
    }

    @Test fun disabled_custom_drawing_order_uses_child_order() {
        lateinit var front: View
        val a = launch { act, col ->
            val stack = object : FrameLayout(act) {
                init { setChildrenDrawingOrderEnabled(false) }
                override fun getChildDrawingOrder(childCount: Int, drawingPosition: Int) = childCount - 1 - drawingPosition
            }
            stack.addView(View(act).apply { feedpulseId("back") }, FrameLayout.LayoutParams(300, 80))
            front = View(act).apply { feedpulseId("front") }
            stack.addView(front, FrameLayout.LayoutParams(300, 80))
            col.add(stack, 100)
        }
        pick(a); tapCenter(a, front)
        assertEquals("front", selected().id)
    }

    @Test fun custom_drawing_order_is_used_by_picker_for_nested_group() {
        lateinit var stack: FrameLayout
        lateinit var first: View
        val a = launch { act, col ->
            stack = FrameLayout(act)
            first = View(act).apply { feedpulseId("custom-front") }
            stack.addView(first, FrameLayout.LayoutParams(300, 80))
            stack.addView(View(act).apply { feedpulseId("default-front") }, FrameLayout.LayoutParams(300, 80))
            col.add(stack, 100)
        }
        Feedpulse.pickTarget(a, PickerOptions(), ChildDrawingOrderResolver { parent ->
            if (parent === stack) listOf(parent.getChildAt(0), parent.getChildAt(1)) else null
        }) { results.add(it) }
        tapCenter(a, first)
        assertEquals("custom-front", selected().id)
    }

    @Test fun custom_order_does_not_override_z_and_falls_back_for_invalid_or_throwing_resolvers() {
        lateinit var stack: FrameLayout
        lateinit var first: View
        lateinit var second: View
        val a = launch { act, col ->
            stack = FrameLayout(act)
            first = View(act).apply { feedpulseId("first") }
            second = View(act).apply { feedpulseId("second"); elevation = 1f }
            stack.addView(first, FrameLayout.LayoutParams(300, 80))
            stack.addView(second, FrameLayout.LayoutParams(300, 80))
            col.add(stack, 100)
        }
        val resolvers = listOf(
            ChildDrawingOrderResolver { if (it === stack) listOf(first, second) else null },
            ChildDrawingOrderResolver { if (it === stack) listOf(first, first) else null },
            ChildDrawingOrderResolver { if (it === stack) listOf(first) else null },
            ChildDrawingOrderResolver { if (it === stack) throw IllegalStateException() else null },
        )
        for (resolver in resolvers) {
            Feedpulse.pickTarget(a, PickerOptions(), resolver) { results.add(it) }
            tapCenter(a, first)
            assertEquals("second", selected().id)
            results.clear()
        }
        second.elevation = 0f
        @Suppress("UNCHECKED_CAST")
        val nullChild = listOf(null, second) as List<View>
        val outsider = View(a)
        for (invalid in listOf(listOf(first, first), listOf(first), listOf(first, outsider), nullChild)) {
            Feedpulse.pickTarget(a, PickerOptions(), ChildDrawingOrderResolver {
                if (it === stack) invalid else null
            }) { results.add(it) }
            tapCenter(a, first)
            assertEquals("second", selected().id)
            results.clear()
        }
        Feedpulse.pickTarget(a, PickerOptions(), ChildDrawingOrderResolver {
            if (it === stack) throw IllegalArgumentException() else null
        }) { results.add(it) }
        tapCenter(a, first)
        assertEquals("second", selected().id)
    }

    @Test fun long_values_are_clamped_to_schema_limits() {
        lateinit var v: View
        val a = launch { act, col -> v = col.add(Button(act).apply { text = "x".repeat(500); feedpulseId("i".repeat(500)) }) }
        pick(a, PickerOptions(labelMaxChars = 999, screenName = "s".repeat(999)))
        tapCenter(a, v)
        assertValid(selected())
    }

    @Test fun json_matches_issue_shape() {
        val t = FeedpulseTarget("Home", id = "a\"b", rect = FeedpulseRect(1.0, 2.0, 3.0, 4.0), label = "x")
        assertEquals(
            """{"platform":"android","screen":"Home","id":"a\"b","rect":{"x":1.0,"y":2.0,"w":3.0,"h":4.0},"label":"x"}""",
            t.toJson(),
        )
    }


    @Test fun react_native_debugging_overlay_is_skipped() {
        lateinit var btn: View
        val a = launch { act, col ->
            val frame = FrameLayout(act)
            btn = Button(act).apply { id = 0x7f0b0002; text = "Pay" }
            frame.addView(btn, FrameLayout.LayoutParams(500, 100))
            frame.addView(DebuggingOverlay(act), FrameLayout.LayoutParams(500, 100))
            col.addView(frame, LinearLayout.LayoutParams(500, 100))
        }
        pick(a)
        tapCenter(a, btn)
        assertEquals("Pay", selected().label)
    }
}
