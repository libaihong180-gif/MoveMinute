package com.example.deskminute

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.deskminute.data.BellyRepository
import com.example.deskminute.data.Exercise
import com.example.deskminute.data.ExerciseRepository
import com.example.deskminute.data.EyeRepository
import com.example.deskminute.data.FaceRepository
import com.example.deskminute.data.NeckRepository
import com.example.deskminute.ui.BackdropView
import com.example.deskminute.ui.BellyView
import com.example.deskminute.ui.EyeView
import com.example.deskminute.ui.FaceView
import com.example.deskminute.ui.NeckView
import com.example.deskminute.ui.Palette
import com.example.deskminute.ui.PreviewView
import com.example.deskminute.ui.boldTypeface
import com.example.deskminute.ui.dp
import com.example.deskminute.ui.gradientBg
import com.example.deskminute.ui.mixColors
import com.example.deskminute.ui.ripple
import com.example.deskminute.ui.roundBg
import com.example.deskminute.ui.withAlpha
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var todayValue: TextView
    private lateinit var totalValue: TextView
    private lateinit var streakValue: TextView
    private lateinit var faceDemo: FaceView
    private lateinit var eyeDemo: EyeView
    private lateinit var neckDemo: NeckView
    private lateinit var bellyDemo: BellyView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Palette.BG_BOTTOM
        window.navigationBarColor = Palette.BG_BOTTOM
        setContentView(buildRoot())
    }

    override fun onResume() {
        super.onResume()
        refreshStats()
        faceDemo.startDemo()
        eyeDemo.startDemo()
        neckDemo.startDemo()
        bellyDemo.startDemo()
    }

    override fun onPause() {
        super.onPause()
        faceDemo.stopDemo()
        eyeDemo.stopDemo()
        neckDemo.stopDemo()
        bellyDemo.stopDemo()
    }

    private fun buildRoot(): View {
        val root = FrameLayout(this)
        root.addView(BackdropView(this), FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
        }
        root.addView(scroll, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(28))
        }
        scroll.addView(col, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
        ))

        col.addView(buildBrandRow())
        col.addView(buildNeckModule())
        col.addView(buildBellyModule())
        col.addView(buildEyeModule())
        col.addView(buildFaceModule())
        col.addView(buildHero())
        col.addView(buildStatsRow())
        col.addView(buildSectionHeader())

        val exercises = ExerciseRepository.all()
        exercises.forEachIndexed { index, ex ->
            val card = buildExerciseCard(index, ex) {
                startActivity(Intent(this, TrainingActivity::class.java).putExtra("exerciseId", ex.id))
            }
            col.addView(card)
        }

        col.addView(TextView(this).apply {
            text = getString(R.string.home_footer)
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        })

        return root
    }

    // ---------- 瘦肚子模块（首页第二张，无关卡单曲卡点） ----------
    private fun buildBellyModule(): View {
        val accent = BellyRepository.COLOR
        val cardBg = gradientBg(
            colors = intArrayOf(
                mixColors(Palette.SURFACE_HI, accent, 0.10f),
                mixColors(Palette.SURFACE, accent, 0.04f)
            ),
            radiusDp = 28,
            orientation = GradientDrawable.Orientation.TOP_BOTTOM,
            strokeDp = 1,
            strokeColor = withAlpha(accent, 70)
        )
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ripple(cardBg, 28, withAlpha(accent, 45))
            setPadding(dp(12), dp(12), dp(12), dp(14))
            isClickable = true
            setOnClickListener {
                startActivity(Intent(this@MainActivity, BellyActivity::class.java))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
                bottomMargin = dp(4)
            }
        }

        val band = FrameLayout(this).apply {
            background = gradientBg(
                colors = intArrayOf(
                    mixColors(Palette.SURFACE_HI, accent, 0.26f),
                    mixColors(Palette.SURFACE, accent, 0.06f)
                ),
                radiusDp = 20,
                orientation = GradientDrawable.Orientation.TL_BR,
                strokeDp = 1,
                strokeColor = withAlpha(accent, 45)
            )
        }
        bellyDemo = BellyView(this)
        band.addView(bellyDemo, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        band.addView(TextView(this).apply {
            text = "腹部微练"
            setTextColor(withAlpha(Palette.TEXT, 210))
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.INK, 150), 10)
            setPadding(dp(9), dp(4), dp(9), dp(4))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START
        ).apply {
            leftMargin = dp(12)
            topMargin = dp(12)
        })
        band.addView(TextView(this).apply {
            text = "单曲卡点"
            setTextColor(accent)
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.INK, 150), 10)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END
        ).apply {
            rightMargin = dp(12)
            topMargin = dp(12)
        })
        card.addView(band, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(150)
        ))

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        titleRow.addView(TextView(this).apply {
            text = "瘦肚子"
            setTextColor(Palette.TEXT)
            textSize = 21f
            setTypeface(boldTypeface())
            includeFontPadding = false
        })
        titleRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        card.addView(titleRow)

        card.addView(TextView(this).apply {
            text = "吸肚子卡点 · 跟着节奏收紧核心"
            setTextColor(Palette.TEXT_SUB)
            textSize = 12.5f
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(9) }
        })

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        bottomRow.addView(TextView(this).apply {
            text = "单曲卡点 · 跟着节奏吸腹"
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        bottomRow.addView(TextView(this).apply {
            text = "开始收腹 →"
            setTextColor(Palette.INK)
            textSize = 14f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            background = gradientBg(
                colors = intArrayOf(accent, mixColors(accent, Color.WHITE, 0.30f)),
                radiusDp = 17,
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            )
            setPadding(dp(18), dp(9), dp(18), dp(9))
        })
        card.addView(bottomRow)
        return card
    }

    // ---------- 颈部运动模块（首页最顶上第一张） ----------
    private fun buildNeckModule(): View {
        val accent = Palette.AMBER
        val cardBg = gradientBg(
            colors = intArrayOf(
                mixColors(Palette.SURFACE_HI, accent, 0.10f),
                mixColors(Palette.SURFACE, accent, 0.04f)
            ),
            radiusDp = 28,
            orientation = GradientDrawable.Orientation.TOP_BOTTOM,
            strokeDp = 1,
            strokeColor = withAlpha(accent, 70)
        )
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ripple(cardBg, 28, withAlpha(accent, 45))
            setPadding(dp(12), dp(12), dp(12), dp(14))
            isClickable = true
            setOnClickListener {
                startActivity(Intent(this@MainActivity, NeckActivity::class.java))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(16)
                bottomMargin = dp(4)
            }
        }

        val band = FrameLayout(this).apply {
            background = gradientBg(
                colors = intArrayOf(
                    mixColors(Palette.SURFACE_HI, accent, 0.26f),
                    mixColors(Palette.SURFACE, accent, 0.06f)
                ),
                radiusDp = 20,
                orientation = GradientDrawable.Orientation.TL_BR,
                strokeDp = 1,
                strokeColor = withAlpha(accent, 45)
            )
        }
        neckDemo = NeckView(this)
        band.addView(neckDemo, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        band.addView(TextView(this).apply {
            text = "颈部微练"
            setTextColor(withAlpha(Palette.TEXT, 210))
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.INK, 150), 10)
            setPadding(dp(9), dp(4), dp(9), dp(4))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START
        ).apply {
            leftMargin = dp(12)
            topMargin = dp(12)
        })
        band.addView(TextView(this).apply {
            text = "3 步"
            setTextColor(accent)
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.INK, 150), 10)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END
        ).apply {
            rightMargin = dp(12)
            topMargin = dp(12)
        })
        card.addView(band, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(150)
        ))

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        titleRow.addView(TextView(this).apply {
            text = "颈部运动"
            setTextColor(Palette.TEXT)
            textSize = 21f
            setTypeface(boldTypeface())
            includeFontPadding = false
        })
        titleRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        card.addView(titleRow)

        card.addView(TextView(this).apply {
            text = "乌龟伸脖 · 横脖子舞 · 米字拉伸，跟着节拍动起来"
            setTextColor(Palette.TEXT_SUB)
            textSize = 12.5f
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(9) }
        })

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        bottomRow.addView(TextView(this).apply {
            text = "节拍同步 · 每步专属 BGM"
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        bottomRow.addView(TextView(this).apply {
            text = "开始护颈 →"
            setTextColor(Palette.INK)
            textSize = 14f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            background = gradientBg(
                colors = intArrayOf(accent, mixColors(accent, Color.WHITE, 0.30f)),
                radiusDp = 17,
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            )
            setPadding(dp(18), dp(9), dp(18), dp(9))
        })
        card.addView(bottomRow)
        return card
    }

    // ---------- 1 分钟瘦脸模块（首页最上方，与腿操卡片统一风格） ----------
    private fun buildFaceModule(): View {
        val accent = Palette.LIME
        val cardBg = gradientBg(
            colors = intArrayOf(
                mixColors(Palette.SURFACE_HI, accent, 0.10f),
                mixColors(Palette.SURFACE, accent, 0.04f)
            ),
            radiusDp = 28,
            orientation = GradientDrawable.Orientation.TOP_BOTTOM,
            strokeDp = 1,
            strokeColor = withAlpha(accent, 70)
        )
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ripple(cardBg, 28, withAlpha(accent, 45))
            setPadding(dp(12), dp(12), dp(12), dp(14))
            isClickable = true
            setOnClickListener {
                startActivity(Intent(this@MainActivity, FaceActivity::class.java))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(16)
                bottomMargin = dp(4)
            }
        }

        // 顶部演示区（与人脸跟练同一套 FaceView）
        val band = FrameLayout(this).apply {
            background = gradientBg(
                colors = intArrayOf(
                    mixColors(Palette.SURFACE_HI, accent, 0.26f),
                    mixColors(Palette.SURFACE, accent, 0.06f)
                ),
                radiusDp = 20,
                orientation = GradientDrawable.Orientation.TL_BR,
                strokeDp = 1,
                strokeColor = withAlpha(accent, 45)
            )
        }
        faceDemo = FaceView(this)
        band.addView(faceDemo, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        band.addView(TextView(this).apply {
            text = "面部微练"
            setTextColor(withAlpha(Palette.TEXT, 210))
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.INK, 150), 10)
            setPadding(dp(9), dp(4), dp(9), dp(4))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START
        ).apply {
            leftMargin = dp(12)
            topMargin = dp(12)
        })
        band.addView(TextView(this).apply {
            text = "3 步"
            setTextColor(accent)
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.INK, 150), 10)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END
        ).apply {
            rightMargin = dp(12)
            topMargin = dp(12)
        })
        card.addView(band, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(150)
        ))

        // 标题 + 时长标签
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        titleRow.addView(TextView(this).apply {
            text = "1 分钟瘦脸"
            setTextColor(Palette.TEXT)
            textSize = 21f
            setTypeface(boldTypeface())
            includeFontPadding = false
        })
        titleRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        card.addView(titleRow)

        // 简短说明
        card.addView(TextView(this).apply {
            text = "鼓腮吸脸 · 舌头交替 · 舌头转圈，跟着节拍动起来"
            setTextColor(Palette.TEXT_SUB)
            textSize = 12.5f
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(9) }
        })

        // 底部：开始按钮
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        bottomRow.addView(TextView(this).apply {
            text = "节拍同步 · 每步专属 BGM"
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        bottomRow.addView(TextView(this).apply {
            text = "开始瘦脸 →"
            setTextColor(Palette.INK)
            textSize = 14f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            background = gradientBg(
                colors = intArrayOf(accent, mixColors(accent, Color.WHITE, 0.30f)),
                radiusDp = 17,
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            )
            setPadding(dp(18), dp(9), dp(18), dp(9))
        })
        card.addView(bottomRow)
        return card
    }

    // ---------- 转眼球模块（首页第二张，与瘦脸卡片同结构） ----------
    private fun buildEyeModule(): View {
        val accent = Palette.CYAN
        val cardBg = gradientBg(
            colors = intArrayOf(
                mixColors(Palette.SURFACE_HI, accent, 0.10f),
                mixColors(Palette.SURFACE, accent, 0.04f)
            ),
            radiusDp = 28,
            orientation = GradientDrawable.Orientation.TOP_BOTTOM,
            strokeDp = 1,
            strokeColor = withAlpha(accent, 70)
        )
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ripple(cardBg, 28, withAlpha(accent, 45))
            setPadding(dp(12), dp(12), dp(12), dp(14))
            isClickable = true
            setOnClickListener {
                startActivity(Intent(this@MainActivity, EyeActivity::class.java))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
                bottomMargin = dp(4)
            }
        }

        // 顶部演示区（与跟练页同一套 EyeView）
        val band = FrameLayout(this).apply {
            background = gradientBg(
                colors = intArrayOf(
                    mixColors(Palette.SURFACE_HI, accent, 0.26f),
                    mixColors(Palette.SURFACE, accent, 0.06f)
                ),
                radiusDp = 20,
                orientation = GradientDrawable.Orientation.TL_BR,
                strokeDp = 1,
                strokeColor = withAlpha(accent, 45)
            )
        }
        eyeDemo = EyeView(this)
        band.addView(eyeDemo, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        band.addView(TextView(this).apply {
            text = "眼部微练"
            setTextColor(withAlpha(Palette.TEXT, 210))
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.INK, 150), 10)
            setPadding(dp(9), dp(4), dp(9), dp(4))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START
        ).apply {
            leftMargin = dp(12)
            topMargin = dp(12)
        })
        band.addView(TextView(this).apply {
            text = "3 步"
            setTextColor(accent)
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.INK, 150), 10)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END
        ).apply {
            rightMargin = dp(12)
            topMargin = dp(12)
        })
        card.addView(band, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(150)
        ))

        // 标题
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        titleRow.addView(TextView(this).apply {
            text = "转眼球"
            setTextColor(Palette.TEXT)
            textSize = 21f
            setTypeface(boldTypeface())
            includeFontPadding = false
        })
        titleRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        card.addView(titleRow)

        // 简短说明
        card.addView(TextView(this).apply {
            text = "上下 · 左右 · 环绕，跟着节拍转动眼球"
            setTextColor(Palette.TEXT_SUB)
            textSize = 12.5f
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(9) }
        })

        // 底部：开始按钮
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        bottomRow.addView(TextView(this).apply {
            text = "节拍同步 · 每步专属 BGM"
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        bottomRow.addView(TextView(this).apply {
            text = "开始转眼 →"
            setTextColor(Palette.INK)
            textSize = 14f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            background = gradientBg(
                colors = intArrayOf(accent, mixColors(accent, Color.WHITE, 0.30f)),
                radiusDp = 17,
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            )
            setPadding(dp(18), dp(9), dp(18), dp(9))
        })
        card.addView(bottomRow)
        return card
    }

    // ---------- 顶部品牌条 ----------
    private fun buildBrandRow(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(Palette.SURFACE, 16, 1, Palette.STROKE)
            setPadding(dp(10), dp(6), dp(12), dp(6))
        }
        brand.addView(View(this).apply {
            background = roundBg(Palette.LIME, 100)
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { rightMargin = dp(7) }
        })
        brand.addView(TextView(this).apply {
            text = getString(R.string.home_brand)
            setTextColor(Palette.TEXT)
            textSize = 12f
            setTypeface(boldTypeface())
        })
        row.addView(brand)
        row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        row.addView(TextView(this).apply {
            text = getString(R.string.home_badge)
            setTextColor(Palette.LIME)
            textSize = 12f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.LIME, 26), 15)
            setPadding(dp(11), dp(6), dp(11), dp(6))
        })
        return row
    }

    // ---------- 大标题 ----------
    private fun buildHero(): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(22), 0, 0)
        }
        wrap.addView(TextView(this).apply {
            text = getString(R.string.home_hero_1)
            setTextColor(Palette.TEXT)
            textSize = 34f
            setTypeface(boldTypeface())
            includeFontPadding = false
        })
        wrap.addView(TextView(this).apply {
            text = getString(R.string.home_hero_2)
            setTextColor(Palette.LIME)
            textSize = 40f
            setTypeface(boldTypeface())
            includeFontPadding = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
        })
        wrap.addView(TextView(this).apply {
            text = getString(R.string.home_subtitle)
            setTextColor(Palette.TEXT_SUB)
            textSize = 13f
            setLineSpacing(dp(5).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        })
        return wrap
    }

    // ---------- 今日 / 累计 / 连续 统计 ----------
    private fun buildStatsRow(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(20) }
        }
        val (t1, v1) = buildStatTile(getString(R.string.stat_today), getString(R.string.unit_ci), Palette.LIME)
        val (t2, v2) = buildStatTile(getString(R.string.stat_total), getString(R.string.unit_ci), Palette.TEXT)
        val (t3, v3) = buildStatTile(getString(R.string.stat_streak), getString(R.string.unit_day), Palette.AMBER)
        todayValue = v1
        totalValue = v2
        streakValue = v3

        t1.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            .apply { rightMargin = dp(10) }
        t2.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            .apply { rightMargin = dp(10) }
        t3.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        row.addView(t1)
        row.addView(t2)
        row.addView(t3)
        return row
    }

    private fun buildStatTile(label: String, unit: String, valueColor: Int): Pair<LinearLayout, TextView> {
        val value = TextView(this).apply {
            text = "0"
            setTextColor(valueColor)
            textSize = 23f
            setTypeface(boldTypeface())
            includeFontPadding = false
        }
        val unitView = TextView(this).apply {
            text = unit
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            setPadding(dp(3), dp(5), 0, 0)
        }
        val valueRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(value)
            addView(unitView)
        }
        val labelView = TextView(this).apply {
            text = label
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
        }
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(Palette.SURFACE, 20, 1, Palette.STROKE)
            setPadding(dp(13), dp(12), dp(13), dp(11))
            addView(valueRow)
            addView(labelView, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(5) })
        }
        return tile to value
    }

    private fun buildSectionHeader(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(26)
                bottomMargin = dp(14)
            }
        }
        row.addView(TextView(this).apply {
            text = getString(R.string.home_section)
            setTextColor(Palette.TEXT)
            textSize = 16f
            setTypeface(boldTypeface())
        })
        row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        row.addView(TextView(this).apply {
            text = getString(R.string.home_section_sub)
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
        })
        return row
    }

    // ---------- 动作卡片 ----------
    private fun buildExerciseCard(index: Int, ex: Exercise, onClick: () -> Unit): View {
        val accent = if (ex.id == ExerciseRepository.DORSIFLEX) Palette.CYAN else Palette.CORAL
        val cardBg = gradientBg(
            colors = intArrayOf(
                mixColors(Palette.SURFACE_HI, accent, 0.10f),
                mixColors(Palette.SURFACE, accent, 0.04f)
            ),
            radiusDp = 28,
            orientation = GradientDrawable.Orientation.TOP_BOTTOM,
            strokeDp = 1,
            strokeColor = withAlpha(accent, 70)
        )
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ripple(cardBg, 28, withAlpha(accent, 45))
            setPadding(dp(12), dp(12), dp(12), dp(14))
            isClickable = true
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
        }

        // 顶部演示区
        val band = FrameLayout(this).apply {
            background = gradientBg(
                colors = intArrayOf(
                    mixColors(Palette.SURFACE_HI, accent, 0.26f),
                    mixColors(Palette.SURFACE, accent, 0.06f)
                ),
                radiusDp = 20,
                orientation = GradientDrawable.Orientation.TL_BR,
                strokeDp = 1,
                strokeColor = withAlpha(accent, 45)
            )
        }
        val preview = PreviewView(this).apply { bind(ex.kind, accent) }
        band.addView(preview, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        band.addView(TextView(this).apply {
            text = String.format(Locale.US, "%02d", index + 1)
            setTextColor(withAlpha(Palette.TEXT, 210))
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.INK, 150), 10)
            setPadding(dp(9), dp(4), dp(9), dp(4))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START
        ).apply {
            leftMargin = dp(12)
            topMargin = dp(12)
        })
        band.addView(TextView(this).apply {
            text = getString(R.string.card_meta)
            setTextColor(accent)
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(Palette.INK, 150), 10)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END
        ).apply {
            rightMargin = dp(12)
            topMargin = dp(12)
        })
        card.addView(band, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(132)
        ))

        // 标题 + 肌群标签
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        titleRow.addView(TextView(this).apply {
            text = ex.title
            setTextColor(Palette.TEXT)
            textSize = 21f
            setTypeface(boldTypeface())
            includeFontPadding = false
        })
        titleRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        titleRow.addView(TextView(this).apply {
            text = ex.muscle.replace("目标：", "")
            setTextColor(accent)
            textSize = 11f
            setTypeface(boldTypeface())
            background = roundBg(withAlpha(accent, 26), 9)
            setPadding(dp(9), dp(4), dp(9), dp(4))
        })
        card.addView(titleRow)

        // 功效说明
        card.addView(TextView(this).apply {
            text = ex.benefit
            setTextColor(Palette.TEXT_SUB)
            textSize = 12.5f
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(4), 0, dp(4), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(9) }
        })

        // 三关节奏
        val stageRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        ex.stages.forEachIndexed { i, stage ->
            val chip = TextView(this).apply {
                text = getString(stage.tabRes) + " · " + stage.bpm
                setTextColor(stage.accent)
                textSize = 11f
                setTypeface(boldTypeface())
                gravity = Gravity.CENTER
                background = roundBg(withAlpha(stage.accent, 22), 10)
                setPadding(0, dp(7), 0, dp(7))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { if (i < ex.stages.size - 1) rightMargin = dp(6) }
            }
            stageRow.addView(chip)
        }
        card.addView(stageRow)

        // 底部：说明 + 开始按钮
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        bottomRow.addView(TextView(this).apply {
            text = getString(R.string.card_foot)
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        bottomRow.addView(TextView(this).apply {
            text = getString(R.string.start_cta)
            setTextColor(Palette.INK)
            textSize = 14f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            background = gradientBg(
                colors = intArrayOf(accent, mixColors(accent, Color.WHITE, 0.30f)),
                radiusDp = 17,
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            )
            setPadding(dp(18), dp(9), dp(18), dp(9))
        })
        card.addView(bottomRow)
        return card
    }

    // ---------- 统计刷新 ----------
    private fun refreshStats() {
        val prefs = getSharedPreferences("desk_pref", MODE_PRIVATE)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayKey = "today_" + fmt.format(Date())
        val todayCount = prefs.getInt(todayKey, 0)
        val total = prefs.getInt("total_count", 0)

        var streak = 0
        val cal = Calendar.getInstance()
        if (prefs.getInt(todayKey, 0) == 0) cal.add(Calendar.DAY_OF_YEAR, -1)
        while (prefs.getInt("today_" + fmt.format(cal.time), 0) > 0) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        todayValue.text = todayCount.toString()
        totalValue.text = total.toString()
        streakValue.text = streak.toString()
    }
}
