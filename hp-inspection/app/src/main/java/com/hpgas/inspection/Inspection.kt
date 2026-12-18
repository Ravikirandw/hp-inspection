package com.hpgas.inspection

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

object Selectors {
    const val HP  = "com.hpgasmi.user.navigationdrawersubmenu"
    const val CAM = "com.oplus.camera"

    const val INSPECT   = "$HP:id/ivInspect"
    const val SAVE      = "$HP:id/save"
    const val NEXT      = "$HP:id/txtNext"
    const val TXT_SAVE  = "$HP:id/txtsave"
    const val SUBMIT    = "$HP:id/txtsubmit"
    const val PHOTO1    = "$HP:id/btnSelectPhoto1"
    const val PHOTO2    = "$HP:id/btnSelectPhoto2"
    const val PHOTO3    = "$HP:id/btnSelectPhoto3"
    const val PHOTO4    = "$HP:id/btnSelectPhoto4"
    const val BTN_SIG   = "$HP:id/btnSignature"
    const val ET_INSTR  = "$HP:id/etinstruction"
    const val SIG_CANVAS = "$HP:id/signature"
    const val SIG_SUBMIT = "$HP:id/submitButton_Signature"
    const val ET_MOBILE  = "$HP:id/etmobileNo"
    const val ET_BIRTH   = "$HP:id/etBirthDate"

    const val SHUTTER = "$CAM:id/shutter_button"
    const val DONE    = "$CAM:id/done_button"

    const val OK        = "android:id/button1"
    const val TEXT1     = "android:id/text1"
    const val YEAR_HDR  = "android:id/date_picker_header_year"
    const val YEAR_LIST = "android:id/date_picker_year_picker"
    const val SAVE_DIALOG_TEXT = "Save Safe Installation"

    const val Q_CYL_VERTICAL   = "Is cylinder kept in vertical position"
    const val Q_CYL_HOTWATER   = "Is cylinder kept in hot water"
    const val Q_CYL_WHERE      = "Where cylinder is kept"
    const val Q_CYL_UTENSILS   = "utensils"
    const val Q_CYL_ADDITIONAL = "Additional cylinder"
    const val Q_CYL_TROLLEY    = "cylinder kept on trolley"

    const val Q_REG_AWARE  = "Is customer aware of correct procedure of fitting regulator"
    const val Q_REG_MAKE   = "Regulator Make"
    const val Q_REG_HPGAS  = "Is the regulator fitted is of HP Gas"
    const val Q_REG_BACKEL = "Backelite Ring"
    const val LBL_BATCH    = "Batch No:"
    const val LBL_SRNO     = "Sr. No:"

    const val Q_HOSE_FITTED  = "Is connecting Hose is properly fitted"
    const val Q_HOSE_VALID   = "Is the connecting Hose within validity period"
    const val Q_HOSE_COVER   = "Is the connecting hose has any cover"
    const val Q_HOSE_LENGTH  = "Is the length of Hose adequate"
    const val Q_HOSE_ROOM    = "Are the Hose and stove in the same room"
    const val Q_HOSE_CRACKS  = "Has the Hose developed any cracks"
    const val Q_HOSE_CONCEAL = "Is Hose concealed"
    const val Q_HOSE_CHANGE  = "Do you want to change Suraksha Hose"

    const val Q_STOVE_TCONN = "Has customer connected 2 stoves with T-connection"
    const val Q_STOVE_ABOVE = "Position of Stove is above level of cylinder"
    const val Q_STOVE_ISI   = "High Thermal efficiency"
    const val Q_STOVE_WORK  = "Is stove working properly at sim position"
    const val Q_STOVE_BLUE  = "Is burner giving blue flame"
    const val LBL_STOVE_TYPE = "Type of Stove"

    const val LBL_LEAK       = "Check for leak in Hose"
    const val Q_GEN_MULTI    = "more than one gas connections"
    const val Q_GEN_KEROSENE = "Kerosene or other fuels"
    const val Q_GEN_FRIDGE   = "Refrigerator kept in the kitchen"
    const val Q_GEN_FLAME    = "other open flame in the kitchen"
}

object NodeFinder {
    fun norm(s: CharSequence?): String =
        s?.toString()?.trim()?.replace(Regex("\\s+"), " ") ?: ""

    fun findFirst(root: AccessibilityNodeInfo, pred: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val q = ArrayDeque<AccessibilityNodeInfo>()
        q.add(root)
        while (q.isNotEmpty()) {
            val n = q.removeFirst()
            if (pred(n)) return n
            for (i in 0 until n.childCount) n.getChild(i)?.let { q.add(it) }
        }
        return null
    }

    fun byId(root: AccessibilityNodeInfo, id: String) =
        findFirst(root) { it.viewIdResourceName == id && it.isEnabled }

    fun byText(root: AccessibilityNodeInfo, text: String) =
        findFirst(root) { norm(it.text) == norm(text) && it.isEnabled }

    fun byTextContains(root: AccessibilityNodeInfo, text: String) =
        findFirst(root) { norm(it.text).contains(norm(text), ignoreCase = true) }

    fun click(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        while (n != null) {
            if (n.isClickable) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            n = n.parent
        }
        return false
    }

    fun chooseAnswer(root: AccessibilityNodeInfo, question: String, answer: String): Boolean {
        val q = byTextContains(root, question) ?: return false
        var container: AccessibilityNodeInfo? = q.parent
        repeat(5) {
            if (container == null) return false
            val rg = findFirst(container) { it.className == "android.widget.RadioGroup" }
            if (rg != null) {
                val rb = findFirst(rg) {
                    it.className == "android.widget.RadioButton" &&
                    norm(it.text) == answer && it.isEnabled
                }
                if (rb != null) return if (rb.isChecked) true else click(rb)
            }
            container = container.parent
        }
        return false
    }

    fun chooseDropdown(root: AccessibilityNodeInfo, labelContains: String): Boolean {
        val label = byTextContains(root, labelContains) ?: return false
        var p: AccessibilityNodeInfo? = label.parent
        repeat(4) {
            if (p == null) return false
            val sp = findFirst(p) { it.className == "android.widget.Spinner" && it.isEnabled }
            if (sp != null) return click(sp)
            p = p.parent
        }
        return false
    }

    fun clickDropdownItem(root: AccessibilityNodeInfo, choice: String): Boolean {
        val item = findFirst(root) {
            it.viewIdResourceName == Selectors.TEXT1 && norm(it.text) == choice
        }
        return item != null && click(item)
    }

    fun setText(node: AccessibilityNodeInfo, value: String): Boolean {
        if (!node.isEditable) return false
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun setTextNearLabel(root: AccessibilityNodeInfo, labelContains: String, value: String): Boolean {
        val label = byTextContains(root, labelContains) ?: return false
        var p: AccessibilityNodeInfo? = label.parent
        repeat(3) {
            if (p == null) return false
            val et = findFirst(p) { it.className == "android.widget.EditText" && it.isEnabled }
            if (et != null) return setText(et, value)
            p = p.parent
        }
        return false
    }

    fun clickHoseValidityField(root: AccessibilityNodeInfo): Boolean {
        val et = findFirst(root) {
           it.className == "android.widget.EditText" && norm(it.hintText) == "MMM/YYYY"
        }
        return et != null && click(et)
    }
}

class Workflow(private val svc: AccessibilityService) {
    companion object {
        @Volatile var active = false
        @Volatile var lastLog = ""
    }

    private val h = Handler(Looper.getMainLooper())
    private var state: State = State.InspectList
    private var lastAction = 0L

    private var cylinderSaved = false
    private var regulatorSaved = false
    private var hoseSaved = false
    private var hoseDateSet = false
    private var stoveSaved = false
    private var stoveTypeSet = false
    private var generalSaved = false
    private var generalLeakFilled = false
    private var scrollAttempts = 0
    private var cameraStep = 0
    private var cameraBusy = false
    private var signatureSubmitted = false
    private var waitListStart = 0L

    enum class State {
        InspectList, Cylinder, Regulator, Hose, HoseDate, HoseEnd,
        Stove, StoveType, General, PersonalInfo, PersonalScroll,
        UploadPhoto, CameraPhoto, Signature, SignatureCanvas, Submit, WaitList
    }

    private fun log(m: String) { lastLog = m; android.util.Log.d("HPWorkflow", m) }

    private fun click(node: AccessibilityNodeInfo): Boolean {
        val ok = NodeFinder.click(node)
        if (ok) lastAction = System.currentTimeMillis()
        return ok
    }

    private fun clickId(root: AccessibilityNodeInfo, id: String): Boolean =
        NodeFinder.byId(root, id)?.let { click(it) } ?: false

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long = 300) {
        svc.dispatchGesture(
            GestureDescription.Builder().addStroke(
                GestureDescription.StrokeDescription(
                    Path().apply { moveTo(x1, y1); lineTo(x2, y2) }, 0, ms
                )
            ).build(), null, null
        )
    }

    fun onEvent(event: AccessibilityEvent, root: AccessibilityNodeInfo) {
        if (!active) return
        if (System.currentTimeMillis() - lastAction < 350) return
        val pkg = event.packageName?.toString() ?: return

        if (state == State.WaitList && System.currentTimeMillis() - waitListStart > 45_000L) {
            log("ERROR: ivInspect did not reappear within 45s â€” stopping")
            active = false
            return
        }

        if (pkg == Selectors.HP) {
            if (NodeFinder.byText(root, Selectors.SAVE_DIALOG_TEXT) != null) {
                clickId(root, Selectors.OK); log("Dialog OK"); return
            }
            handleHp(root)
        } else if (pkg == Selectors.CAM) {
            handleCamera(root)
        }
    }

    private fun handleHp(root: AccessibilityNodeInfo) {
        when (state) {
            State.InspectList -> {
                if (clickId(root, Selectors.INSPECT)) {
                    state = State.Cylinder; log("Inspect tapped")
                }
            }
            State.Cylinder -> handleCylinder(root)
            State.Regulator -> handleRegulator(root)
            State.Hose -> handleHose(root)
            State.HoseDate -> handleHoseDate(root)
            State.HoseEnd -> handleHoseEnd(root)
            State.Stove -> handleStove(root)
            State.StoveType -> handleStoveType(root)
            State.General -> handleGeneral(root)
            State.PersonalInfo -> handlePersonal(root)
            State.PersonalScroll -> handlePersonalScroll(root)
            State.UploadPhoto -> handleUploadPhoto(root)
            State.Signature -> handleSignature(root)
            State.SignatureCanvas -> handleSignatureCanvas(root)
            State.Submit -> handleSubmit(root)
            State.WaitList -> {
                val inspect = NodeFinder.byId(root, Selectors.INSPECT)
                if (inspect != null && inspect.isEnabled) {
                    state = State.InspectList
                    log("Back to list â€” ready for next")
                }
            }
            else -> {}
        }
    }

    private fun handleCylinder(root: AccessibilityNodeInfo) {
        NodeFinder.chooseAnswer(root, Selectors.Q_CYL_VERTICAL, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_CYL_HOTWATER, "No")
        NodeFinder.chooseAnswer(root, Selectors.Q_CYL_WHERE, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_CYL_UTENSILS, "No")
        NodeFinder.chooseAnswer(root, Selectors.Q_CYL_ADDITIONAL, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_CYL_TROLLEY, "Yes")

        if (!cylinderSaved) {
            NodeFinder.byId(root, Selectors.SAVE)?.let {
                click(it); cylinderSaved = true; log("Cylinder Save tapped")
            }
            return
        }
        val next = NodeFinder.byId(root, Selectors.NEXT)
        if (next != null && next.isEnabled) {
            click(next); cylinderSaved = false
            state = State.Regulator; log("â†’ Regulator")
        }
    }

    private fun handleRegulator(root: AccessibilityNodeInfo) {
        NodeFinder.chooseAnswer(root, Selectors.Q_REG_AWARE, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_REG_HPGAS, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_REG_BACKEL, "Yes")

        val hpclItem = NodeFinder.findFirst(root) {
            it.viewIdResourceName == Selectors.TEXT1 && NodeFinder.norm(it.text) == "HPCL"
        }
        if (hpclItem != null) {
            NodeFinder.click(hpclItem)
        } else {
            NodeFinder.chooseDropdown(root, Selectors.Q_REG_MAKE)
        }

        NodeFinder.setTextNearLabel(root, Selectors.LBL_BATCH, "Q")
        NodeFinder.setTextNearLabel(root, Selectors.LBL_SRNO, "A")

        if (!regulatorSaved) {
            NodeFinder.byId(root, Selectors.SAVE)?.let {
                click(it); regulatorSaved = true; log("Regulator Save tapped")
            }
            return
        }
        val next = NodeFinder.byId(root, Selectors.NEXT)
        if (next != null && next.isEnabled) {
            click(next); regulatorSaved = false; hoseDateSet = false
            state = State.Hose; log("â†’ Hose")
        }
    }

    private fun handleHose(root: AccessibilityNodeInfo) {
        NodeFinder.chooseAnswer(root, Selectors.Q_HOSE_FITTED, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_HOSE_VALID, "Yes")

        if (!hoseDateSet) {
            if (NodeFinder.clickHoseValidityField(root)) {
                state = State.HoseDate; log("Opening date picker"); return
            }
            swipe(800f, 1900f, 800f, 900f, 250)
            return
        }

        NodeFinder.chooseAnswer(root, Selectors.Q_HOSE_COVER, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_HOSE_LENGTH, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_HOSE_ROOM, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_HOSE_CRACKS, "No")
        NodeFinder.chooseAnswer(root, Selectors.Q_HOSE_CONCEAL, "No")

        if (NodeFinder.byTextContains(root, Selectors.Q_HOSE_CHANGE) == null) {
            swipe(800f, 1900f, 800f, 900f, 250)
        } else {
            NodeFinder.chooseAnswer(root, Selectors.Q_HOSE_CHANGE, "No")
            state = State.HoseEnd
        }
    }

    private fun handleHoseDate(root: AccessibilityNodeInfo) {
        val yearList = NodeFinder.byId(root, Selectors.YEAR_LIST)
        if (yearList != null) {
            val y = NodeFinder.findFirst(yearList) {
                it.viewIdResourceName == Selectors.TEXT1 && NodeFinder.norm(it.text) == "2030"
            }
            if (y != null) { click(y); log("Year 2030 selected"); return }
            val r = Rect(); yearList.getBoundsInScreen(r)
            swipe(r.centerX().toFloat(), r.bottom - 100f, r.centerX().toFloat(), r.top + 100f, 300)
            return
        }
        val yearHdr = NodeFinder.byId(root, Selectors.YEAR_HDR)
        if (yearHdr != null) {
            if (NodeFinder.norm(yearHdr.text) == "2030") {
                NodeFinder.byId(root, Selectors.OK)?.let {
                    click(it); log("Date OK â€” 2030 set")
                }
            } else {
                click(yearHdr); log("Opening year list")
            }
            return
        }
        val field = NodeFinder.findFirst(root) {
            it.className == "android.widget.EditText" && NodeFinder.norm(it.hintText) == "MMM/YYYY"
        }
        if (field != null) {
            hoseDateSet = true; state = State.Hose; log("Date picker closed â€” resume Hose")
        }
    }

    private fun handleHoseEnd(root: AccessibilityNodeInfo) {
        if (!hoseSaved) {
            NodeFinder.byId(root, Selectors.SAVE)?.let {
                click(it); hoseSaved = true; log("Hose Save tapped")
            }
            return
        }
        val next = NodeFinder.byId(root, Selectors.NEXT)
        if (next != null && next.isEnabled) {
            click(next); hoseSaved = false
            state = State.Stove; log("â†’ Stove")
        }
    }

    private fun handleStove(root: AccessibilityNodeInfo) {
        NodeFinder.chooseAnswer(root, Selectors.Q_STOVE_TCONN, "No")
        NodeFinder.chooseAnswer(root, Selectors.Q_STOVE_ABOVE, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_STOVE_ISI, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_STOVE_WORK, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_STOVE_BLUE, "Yes")

        if (!stoveTypeSet) {
            if (NodeFinder.chooseDropdown(root, Selectors.LBL_STOVE_TYPE)) {
                state = State.StoveType; log("Stove dropdown opened")
            }
            return
        }
        if (!stoveSaved) {
            NodeFinder.byId(root, Selectors.SAVE)?.let {
                click(it); stoveSaved = true; log("Stove Save tapped")
            }
            return
        }
        val next = NodeFinder.byId(root, Selectors.NEXT)
        if (next != null && next.isEnabled) {
            click(next); stoveSaved = false; stoveTypeSet = false
            state = State.General; log("â†’ General")
        }
    }

    private fun handleStoveType(root: AccessibilityNodeInfo) {
        if (NodeFinder.clickDropdownItem(root, "Two Burner")) {
            stoveTypeSet = true; state = State.Stove
            log("Two Burner selected")
        }
    }

    private fun handleGeneral(root: AccessibilityNodeInfo) {
        if (!generalLeakFilled) {
            if (NodeFinder.setTextNearLabel(root, Selectors.LBL_LEAK, "k")) {
                generalLeakFilled = true; log("Leak field filled")
            }
        }
        NodeFinder.chooseAnswer(root, Selectors.Q_GEN_MULTI, "No")
        NodeFinder.chooseAnswer(root, Selectors.Q_GEN_KEROSENE, "No")
        NodeFinder.chooseAnswer(root, Selectors.Q_GEN_FRIDGE, "Yes")
        NodeFinder.chooseAnswer(root, Selectors.Q_GEN_FLAME, "No")

        if (!generalSaved) {
            NodeFinder.byId(root, Selectors.SAVE)?.let {
                click(it); generalSaved = true; log("General Save tapped")
            }
            return
        }
        val next = NodeFinder.byId(root, Selectors.NEXT)
        if (next != null && next.isEnabled) {
            click(next); generalSaved = false; generalLeakFilled = false
            state = State.PersonalInfo; log("â†’ Personal Info")
        }
    }

    private fun handlePersonal(root: AccessibilityNodeInfo) {
        NodeFinder.byId(root, Selectors.ET_MOBILE)?.let { NodeFinder.setText(it, "9634578946") }
        NodeFinder.byId(root, Selectors.ET_BIRTH)?.let { NodeFinder.setText(it, "01011997") }
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        scrollAttempts = 0
        state = State.PersonalScroll
        log("Personal filled â€” scrolling for Save")
    }

    private fun handlePersonalScroll(root: AccessibilityNodeInfo) {
        val save = NodeFinder.byId(root, Selectors.TXT_SAVE)
        if (save != null && save.isClickable && save.isEnabled) {
            click(save); state = State.UploadPhoto
            log("Personal Save tapped â†’ Upload Photo")
            return
        }
        if (scrollAttempts < 5) {
            scrollAttempts++
            swipe(800f, 2100f, 800f, 500f, 500)
            log("Scroll Personal ($scrollAttempts/5)")
        } else {
            log("ERROR: txtsave not visible after 5 scrolls")
            active = false
        }
    }

    private fun handleUploadPhoto(root: AccessibilityNodeInfo) {
        when (cameraStep) {
            0 -> if (clickId(root, Selectors.PHOTO1)) { cameraStep = 1; state = State.CameraPhoto; log("Photo 1") }
            1 -> if (clickId(root, Selectors.PHOTO2)) { cameraStep = 2; state = State.CameraPhoto; log("Photo 2") }
            2 -> if (clickId(root, Selectors.PHOTO3)) { cameraStep = 3; state = State.CameraPhoto; log("Photo 3") }
            3 -> if (clickId(root, Selectors.PHOTO4)) { cameraStep = 4; state = State.CameraPhoto; log("Photo 4") }
            4 -> {
                NodeFinder.byId(root, Selectors.ET_INSTR)?.let { NodeFinder.setText(it, "K") }
                state = State.Signature; log("Instruction K set â†’ Signature")
            }
        }
    }

    private fun handleCamera(root: AccessibilityNodeInfo) {
        if (cameraBusy) return
        val shutter = NodeFinder.byId(root, Selectors.SHUTTER)
        if (shutter != null) {
            cameraBusy = true
            click(shutter)
            h.postDelayed({
                val r2 = svc.rootInActiveWindow
                if (r2 != null) {
                    NodeFinder.byId(r2, Selectors.DONE)?.let { click(it) }
                }
                state = State.UploadPhoto
                h.postDelayed({ cameraBusy = false }, 1000)
            }, 1500)
        }
    }

    private fun handleSignature(root: AccessibilityNodeInfo) {
        if (clickId(root, Selectors.BTN_SIG)) {
            state = State.SignatureCanvas; log("Signature dialog opened")
        }
    }

    private fun handleSignatureCanvas(root: AccessibilityNodeInfo) {
        if (signatureSubmitted) return
        val canvas = NodeFinder.byId(root, Selectors.SIG_CANVAS) ?: return
        signatureSubmitted = true
        val r = Rect(); canvas.getBoundsInScreen(r)
        svc.dispatchGesture(
            GestureDescription.Builder().addStroke(
                GestureDescription.StrokeDescription(
                    Path().apply {
                        moveTo(r.exactCenterX(), r.exactCenterY())
                        lineTo(r.exactCenterX() + 1f, r.exactCenterY() + 1f)
                    }, 0, 50
                )
            ).build(), null, null
        )
        h.postDelayed({
            NodeFinder.byId(svc.rootInActiveWindow ?: return@postDelayed, Selectors.SIG_SUBMIT)?.let {
                click(it); state = State.Submit
                log("Signature submitted â†’ Submit")
            }
        }, 250)
    }

    private fun handleSubmit(root: AccessibilityNodeInfo) {
        if (clickId(root, Selectors.SUBMIT)) {
            cylinderSaved = false; regulatorSaved = false; hoseSaved = false
            hoseDateSet = false; stoveSaved = false; stoveTypeSet = false
            generalSaved = false; generalLeakFilled = false
            scrollAttempts = 0; cameraStep = 0; signatureSubmitted = false
            state = State.WaitList
            waitListStart = System.currentTimeMillis()
            log("Submitted â€” waiting for list")
        }
    }
}

class InspectionAccessibilityService : AccessibilityService() {
    lateinit var workflow: Workflow
        private set

    override fun onServiceConnected() {
        workflow = Workflow(this)
        Workflow.active = true
        rootInActiveWindow?.let {
            val ev = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
            workflow.onEvent(ev, it)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val root = rootInActiveWindow ?: return
        workflow.onEvent(event, root)
    }

    override fun onInterrupt() {}
}

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private val h = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }
        val btnSettings = Button(this).apply {
            text = "1. Open Accessibility Settings"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        val btnToggle = Button(this).apply {
            text = "2. Start / Stop Workflow"
            setOnClickListener {
                Workflow.active = !Workflow.active
                status.text = "Active: ${Workflow.active}"
            }
        }
        status = TextView(this).apply {
            text = "Enable HP Inspection in Accessibility, then Start"
            setPadding(0, 32, 0, 0)
        }
        ll.addView(btnSettings); ll.addView(btnToggle); ll.addView(status)
        setContentView(ll)

        h.postDelayed(object : Runnable {
            override fun run() {
                status.text = "Active: ${Workflow.active}\n${Workflow.lastLog}"
                h.postDelayed(this, 500)
            }
        }, 500)
    }
}
