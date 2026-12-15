package com.shadowfall.shadowcore.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import com.shadowfall.shadowcore.levels.LevelDefinition
import com.shadowfall.shadowcore.levels.ShadowfallCampaign
import com.shadowfall.shadowcore.levels.CampaignProgressStore

data class GameSettings(
    val language: String = "en", val graphics: String = "high",
    val masterVolume: Int = 100, val musicVolume: Int = 75, val sfxVolume: Int = 100,
    val vibration: Boolean = true, val difficulty: String = "normal"
) {
    companion object {
        fun load(context: Context): GameSettings {
            val p = context.getSharedPreferences("shadowfall_settings", Context.MODE_PRIVATE)
            return GameSettings(p.getString("language","en") ?: "en", p.getString("graphics","high") ?: "high",
                p.getInt("master",100), p.getInt("music",75), p.getInt("sfx",100),
                p.getBoolean("vibration",true), p.getString("difficulty","normal") ?: "normal")
        }
    }
    fun save(context: Context) {
        context.getSharedPreferences("shadowfall_settings", Context.MODE_PRIVATE).edit()
            .putString("language",language).putString("graphics",graphics).putInt("master",masterVolume)
            .putInt("music",musicVolume).putInt("sfx",sfxVolume).putBoolean("vibration",vibration)
            .putString("difficulty",difficulty).apply()
    }
}

/** Offline campaign and settings shell; stages come from the gameplay campaign registry. */
class GameMenuView(context: Context, private val onStartGame: (LevelDefinition, GameSettings) -> Unit) : ScrollView(context) {
    private val app = context
    private var settings = GameSettings.load(context)
    private var selectedWorld = 0
    private val campaignProgress = CampaignProgressStore(context)
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(28,24,28,36)
        setBackgroundColor(Color.rgb(12,8,22))
    }
    init { setBackgroundColor(Color.rgb(12,8,22)); isFillViewport = true; addView(panel); showHome() }

    private fun t(en:String, fa:String, ps:String, ar:String):String =
        when(settings.language) { "fa"->fa; "ps"->ps; "ar"->ar; else->en }

    private fun label(value:String, size:Float=16f, color:Int=Color.WHITE) =
        TextView(app).apply { text=value; textSize=size; setTextColor(color); gravity=Gravity.CENTER; setPadding(8,12,8,12) }

    private fun action(value:String, click:()->Unit) = Button(app).apply {
        text=value; isAllCaps=false; setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(74,35,91))
        setOnClickListener { click() }
        layoutParams=LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,54).apply { setMargins(0,7,0,7) }
    }

    private fun heading(title:String, subtitle:String) {
        panel.removeAllViews()
        panel.addView(label("SHADOWFALL",30f,Color.rgb(231,190,255)))
        panel.addView(label(title,23f,Color.rgb(255,190,112)))
        panel.addView(label(subtitle,13f,Color.LTGRAY))
    }

    private fun showHome() {
        heading(t("MAIN MENU","منوی اصلی","مینو اصلي","القائمة الرئيسية"),
            t("Seven worlds • 100 stages • No mercy","هفت جهان • ۱۰۰ مرحله • بدون رحم","اووه نړۍ • ۱۰۰ پړاوونه","٧ عوالم • ١٠٠ مرحلة"))
        panel.addView(action(t("PLAY","شروع بازی","لوبه پیل","ابدأ اللعب")) { showWorlds() })
        panel.addView(action(t("SETTINGS","تنظیمات","امستنې","الإعدادات")) { showSettings() })
        panel.addView(action(t("CAMPAIGN","کمپین","کمپاین","الحملة")) { showWorlds() })
        panel.addView(label(t("Progress: ","پیشرفت: ","پرمختګ: ","التقدم: ")+campaignProgress.completedCount()+"/100",14f,Color.rgb(180,150,210)))
        panel.addView(label("MOTHER JANDH ENJOY  •  SHADOWCORE",12f,Color.GRAY))
    }

    private fun showWorlds() {
        heading(t("CHOOSE YOUR WORLD","انتخاب جهان","نړۍ وټاکئ","اختر عالمك"),
            t("Seven worlds. Each final stage has its guardian.","هفت جهان؛ مرحله پایانی هر جهان باس اختصاصی دارد.","اووه نړۍ؛ وروستی پړاو د باس جګړه ده.","سبعة عوالم، ولكل عالم زعيم في مرحلته الأخيرة."))
        ShadowfallCampaign.worldDefinitions.forEachIndexed { index, world ->
            val count=ShadowfallCampaign.stageCounts[index]
            panel.addView(action((index+1).toString()+". "+world.name+" • "+count+" "+t("stages","مرحله","پړاوونه","مراحل")) {
                selectedWorld=index; showStages()
            })
        }
        panel.addView(action(t("BACK","بازگشت","شاته","رجوع")) { showHome() })
    }

    private fun showStages() {
        val world=ShadowfallCampaign.worldDefinitions[selectedWorld]
        heading(world.name,t("Select a stage","یک مرحله را انتخاب کن","یو پړاو وټاکئ","اختر مرحلة"))
        for(stage in 1..ShadowfallCampaign.stageCounts[selectedWorld]) {
            val level=ShadowfallCampaign.level(selectedWorld,stage) ?: continue
            val boss=if(level.kind.name=="BOSS") " • BOSS" else ""
            val unlocked = campaignProgress.isUnlocked(level)
            val completed = campaignProgress.isCompleted(level)
            val state = when {
                completed -> " ✓"
                !unlocked -> " 🔒"
                else -> ""
            }
            val text=stage.toString().padStart(2,'0')+" | "+level.title+" | "+t("Difficulty","سختی","ستونزمنتیا","الصعوبة")+" "+level.difficulty+boss+state
            val stageButton = action(text) { if (unlocked) onStartGame(level,settings) }
            stageButton.isEnabled = unlocked
            stageButton.alpha = if (unlocked) 1f else 0.42f
            panel.addView(stageButton)
        }
        panel.addView(action(t("BACK TO WORLDS","بازگشت به جهان‌ها","نړۍ ته ستنېدل","العودة للعوالم")) { showWorlds() })
    }

    private fun showSettings() {
        heading(t("SETTINGS","تنظیمات","امستنې","الإعدادات"),
            t("Changes are saved on this device.","تغییرات روی همین دستگاه ذخیره می‌شوند.","بدلونونه په همدې وسیله کې ساتل کېږي.","يتم حفظ التغييرات على هذا الجهاز."))
        panel.addView(label(t("LANGUAGE","زبان","ژبه","اللغة"),16f,Color.rgb(255,190,112)))
        addChoice(listOf("English","فارسی","پښتو","العربية"),listOf("en","fa","ps","ar"),settings.language) {
            settings=settings.copy(language=it); settings.save(app); showSettings()
        }
        panel.addView(label(t("GRAPHICS QUALITY","کیفیت گرافیک","د ګرافیک کیفیت","جودة الرسومات"),16f,Color.rgb(255,190,112)))
        addChoice(listOf("Low","Medium","High","Ultra"),listOf("low","medium","high","ultra"),settings.graphics) {
            settings=settings.copy(graphics=it); settings.save(app)
        }
        addVolume(t("MASTER VOLUME","صدای اصلی","اصلي غږ","الصوت الرئيسي"),settings.masterVolume) { settings=settings.copy(masterVolume=it); settings.save(app) }
        addVolume(t("MUSIC VOLUME","صدای موسیقی","د موسیقۍ غږ","صوت الموسيقى"),settings.musicVolume) { settings=settings.copy(musicVolume=it); settings.save(app) }
        addVolume(t("SOUND EFFECTS","افکت‌های صوتی","غږیز اغېزونه","المؤثرات الصوتية"),settings.sfxVolume) { settings=settings.copy(sfxVolume=it); settings.save(app) }
        panel.addView(label(t("DIFFICULTY","درجه سختی","د ستونزمنتیا کچه","مستوى الصعوبة"),16f,Color.rgb(255,190,112)))
        addChoice(listOf("Normal","Hard","Nightmare"),listOf("normal","hard","nightmare"),settings.difficulty) {
            settings=settings.copy(difficulty=it); settings.save(app)
        }
        panel.addView(action(t("VIBRATION: ","لرزش: ","رېږدېدل: ","الاهتزاز: ")+(if(settings.vibration) "ON" else "OFF")) {
            settings=settings.copy(vibration=!settings.vibration); settings.save(app); showSettings()
        })
        panel.addView(action(t("BACK","بازگشت","شاته","رجوع")) { showHome() })
    }

    private fun addChoice(labels:List<String>, values:List<String>, selected:String, changed:(String)->Unit) {
        val spinner=Spinner(app)
        spinner.adapter=ArrayAdapter(app,android.R.layout.simple_spinner_dropdown_item,labels)
        spinner.setSelection(values.indexOf(selected).coerceAtLeast(0))
        spinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent:AdapterView<*>?) = Unit
            override fun onItemSelected(parent:AdapterView<*>?, view:View?, position:Int, id:Long) {
                if(values[position]!=selected) changed(values[position])
            }
        }
        panel.addView(spinner)
    }

    private fun addVolume(title:String,value:Int,changed:(Int)->Unit) {
        panel.addView(label(title+" • "+value+"%",14f,Color.WHITE))
        panel.addView(SeekBar(app).apply {
            max=100; progress=value
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar:SeekBar?,progress:Int,fromUser:Boolean) { if(fromUser) changed(progress) }
                override fun onStartTrackingTouch(seekBar:SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar:SeekBar?) = Unit
            })
        })
    }
}
