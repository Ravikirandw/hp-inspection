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

    fun boundsOk(node: AccessibilityNodeInfo): Boolean {
        val r = Rect()
        node.getBoundsInScreen(r)
        return r.width() >= 60 && r.height() >= 20
    }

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
        findFirst(root) { it.viewIdResourceName == id && it.isEnabled && boundsOk(it) }

    fun byText(root: AccessibilityNodeInfo, text: String) =
        findFirst(root) { norm(it.text) == norm(text) && it.isEnabled && boundsOk(it) }

    fun byTextContains(root: AccessibilityNodeInfo, text: String) =
        findFirst(root) { norm(it.text).contains(norm(text), ignoreCase = true) && boundsOk(it) }

    fun findAnswerRadio(root: AccessibilityNodeInfo, question: String, answer: String): AccessibilityNodeInfo? {
        // Match the question text, then choose the nearest matching RadioButton
        // by vertical screen position. This mirrors the proven PowerShell logic
        // and does not depend on Android exposing a RadioGroup in the tree.
        val q = findFirst(root) {
            val visibleText = norm(it.text)
            val description = norm(it.contentDescription)
            (visibleText.contains(norm(question), ignoreCase = true) ||
                description.contains(norm(question), ignoreCase = true)) &&
                boundsOk(it)
        } ?: return null

        val questionBounds = Rect()
        q.getBoundsInScreen(questionBounds)
        val questionCenterY = questionBounds.centerY()

        var best: AccessibilityNodeInfo? = null
        var bestDistance = Int.MAX_VALUE
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.className == "android.widget.RadioButton" &&
                norm(node.text).equals(answer, ignoreCase = true) &&
                node.isEnabled && boundsOk(node)) {
                val bounds = Rect()
                node.getBoundsInScreen(bounds)
                val distance = kotlin.math.abs(bounds.centerY() - questionCenterY)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = node
                }
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
        }

        // The PowerShell workflow uses a 180px vertical matching window too.
        return best?.takeIf { bestDistance <= 180 }
    }

    fun chooseDropdown(root: AccessibilityNodeInfo, labelContains: String): AccessibilityNodeInfo? {
        val label = byTextContains(root, labelContains) ?: return null
        var p: AccessibilityNodeInfo? = label.parent
        repeat(4) {
            if (p == null) return null
            val sp = findFirst(p) { it.className == "android.widget.Spinner" && it.isEnabled && boundsOk(it) }
            if (sp != null) return sp
            p = p.parent
        }
        return null
    }

    fun findDropdownItem(root: AccessibilityNodeInfo, choice: String): AccessibilityNodeInfo? =
        findFirst(root) {
            it.viewIdResourceName == Selectors.TEXT1 &&
                norm(it.text).equals(choice, ignoreCase = true) &&
                it.isEnabled && boundsOk(it)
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

    fun findHoseValidityField(root: AccessibilityNodeInfo): AccessibilityNodeInfo? =
        findFirst(root) {
            it.className == "android.widget.EditText" && norm(it.hintText) == "MMM/YYYY" && boundsOk(it)
        }
}

class Workflow(private val svc: AccessibilityService) {
    companion object {
        @Volatile var active = false
        @Volatile var lastLog = ""
        @Volatile var serviceInstance: InspectionAccessibilityService? = null
    }

    private val h = Handler(Looper.getMainLooper())
    private var state: State = State.InspectList

    private var cylinderSaved = false
    private var regulatorSaved = false
    private var hoseSaved = false
    private var hoseDateSet = false
    private var year2030TapSent = false
    private var stoveSaved = false
    private var stoveTypeSet = false
    private var generalSaved = false
    private var generalLeakFilled = false
    private var scrollAttempts = 0
    private var cameraStep = 0
    private var cameraBusy = false
    private var signatureSubmitted = false
    private var waitListStart = 0L
    private var regMakeSelected = false
    private var regMakePopupOpened = false
    private var regHpclTapSent = false
    private var regPopupBackSent = false
    private var regFieldsFilled = false
    private var personalFilled = false

    private val actionClickTried = mutableSetOf<String>()

    enum class State {
        InspectList, Cylinder, Regulator, Hose, HoseDate, HoseEnd,
        Stove, StoveType, General, PersonalInfo, PersonalScroll,
        UploadPhoto, CameraPhoto, Signature, SignatureCanvas, Submit, WaitList
    }

    private fun log(m: String) {
        lastLog = m
        android.util.Log.d("HPWorkflow", m)
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!active) return
            val root = svc.rootInActiveWindow
            if (root != null) {
                val pkg = root.packageName?.toString()
                if (pkg == Selectors.HP) {
                    if (NodeFinder.byText(root, Selectors.SAVE_DIALOG_TEXT) != null) {
                        reliableClick(root, Selectors.OK, "dialog_ok")
                        log("Dialog OK")
                    } else {
                        handleHp(root)
                    }
                } else if (pkg == Selectors.CAM) {
                    handleCamera(root)
                }
            }
            h.postDelayed(this, 550L)
        }
    }

    fun startTick() {
        h.removeCallbacks(tickRunnable)
        h.postDelayed(tickRunnable, 400L)
    }

    fun onEvent(event: AccessibilityEvent, root: AccessibilityNodeInfo) {
        if (!active) return
        h.removeCallbacks(tickRunnable)
        h.postDelayed(tickRunnable, 250L)
    }

    private fun tapNode(node: AccessibilityNodeInfo) {
        val r = Rect()
        node.getBoundsInScreen(r)
        if (r.width() <= 0 || r.height() <= 0) {
            log("TAP FAILED: invalid bounds " + r)
            return
        }
        val x = r.exactCenterX()
        val y = r.exactCenterY()
        val gesture = GestureDescription.Builder()
            .addStroke(
                GestureDescription.StrokeDescription(
                    Path().apply { moveTo(x, y); lineTo(x + 0.1f, y + 0.1f) },
                    0,
                    120
                )
            )
            .build()
        val accepted = svc.dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription) {
                log("SCREEN TAP completed at " + x.toInt() + "," + y.toInt())
            }
            override fun onCancelled(gestureDescription: GestureDescription) {
                log("SCREEN TAP CANCELLED at " + x.toInt() + "," + y.toInt())
            }
        }, null)
        log("SCREEN TAP " + (if (accepted) "dispatched" else "REJECTED") +
            " at " + x.toInt() + "," + y.toInt() + " bounds=" + r)
    }

    private fun reliableClick(node: AccessibilityNodeInfo, key: String) {
        if (key !in actionClickTried) {
            actionClickTried.add(key)
            val ok = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            if (!ok) tapNode(node)
        } else {
            tapNode(node)
        }
    }

    private fun reliableClick(root: AccessibilityNodeInfo, id: String, key: String): Boolean {
        val n = NodeFinder.byId(root, id) ?: return false
        reliableClick(n, key)
        return true
    }

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long = 350) {
        svc.dispatchGesture(
            GestureDescription.Builder().addStroke(
                GestureDescription.StrokeDescription(
                    Path().apply { moveTo(x1, y1); lineTo(x2, y2) }, 0, ms
                )
            ).build(), null, null
        )
    }

    private fun handleHp(root: AccessibilityNodeInfo) {
        if (state == State.WaitList && System.currentTimeMillis() - waitListStart > 45_000L) {
            log("ERROR: ivInspect did not reappear within 45s — stopping")
            active = false
            return
        }

        // The HP Gas screen can advance to Regulator even when the Next
        // click does not produce the expected state transition. Detect the
        // visible Regulator question in the active accessibility tree and
        // recover the workflow state without changing Cylinder answer logic.
        if (state == State.Cylinder &&
            NodeFinder.byTextContains(root, Selectors.Q_REG_AWARE) != null) {
            state = State.Regulator
            cylinderSaved = false
            actionClickTried.clear()
            log("Detected Regulator page — state corrected")
        }

        when (state) {
            State.InspectList -> {
                val inspect = NodeFinder.byId(root, Selectors.INSPECT)
                if (inspect != null) {
                    reliableClick(inspect, "inspect")
                    state = State.Cylinder
                    actionClickTried.clear()
                    log("Inspect tapped")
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
                if (inspect != null) {
                    state = State.InspectList
                    actionClickTried.clear()
                    log("Back to list — ready for next")
                }
            }
            else -> {}
        }
    }

    private fun ensureAnswers(root: AccessibilityNodeInfo, pairs: List<Pair<String, String>>): Boolean {
        for ((q, a) in pairs) {
            val rb = NodeFinder.findAnswerRadio(root, q, a)
            if (rb == null) {
                log("Question not found: $q")
                return false
            }
            if (rb.isChecked) continue

            // Use a real screen-coordinate tap on the RadioButton itself.
            // Some HP Gas RadioButtons report ACTION_CLICK success without changing selection.
            val bounds = Rect()
            rb.getBoundsInScreen(bounds)
            if (bounds.width() < 60 || bounds.height() < 20) {
                log("Radio button has invalid bounds: $q")
                return false
            }
            tapNode(rb)
            log("Tapping $a for: $q at ${bounds.centerX()},${bounds.centerY()} — waiting to verify")
            return false
        }
        log("All visible answers verified")
        return true
    }

    private fun handleCylinder(root: AccessibilityNodeInfo) {
        val answers = listOf(
            Selectors.Q_CYL_VERTICAL to "Yes",
            Selectors.Q_CYL_HOTWATER to "No",
            Selectors.Q_CYL_WHERE to "Yes",
            Selectors.Q_CYL_UTENSILS to "No",
            Selectors.Q_CYL_ADDITIONAL to "Yes",
            Selectors.Q_CYL_TROLLEY to "Yes"
        )
        if (!ensureAnswers(root, answers)) return

        if (!cylinderSaved) {
            if (reliableClick(root, Selectors.SAVE, "cyl_save")) {
                cylinderSaved = true
                log("Cylinder Save tapped")
            }
            return
        }

        if (reliableClick(root, Selectors.NEXT, "cyl_next")) {
            cylinderSaved = false
            actionClickTried.clear()
            state = State.Regulator
            log("→ Regulator")
        }
    }

    private fun handleRegulator(root: AccessibilityNodeInfo) {
        // Android exposes an open Spinner popup as a separate root window.
        // Handle it before searching for regulator questions, which are
        // temporarily absent from that popup-only accessibility tree.
        val hpcl = NodeFinder.findDropdownItem(root, "HPCL")
        if (hpcl != null) {
            if (hpcl.isChecked) {
                // The checked row already represents the selected make.
                // Request Back only once while this popup is open.
                if (!regPopupBackSent) {
                    regPopupBackSent = true
                    val closed = svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                    log("HPCL already checked; closing dropdown once: " + closed)
                }
            } else if (!regHpclTapSent) {
                // Send exactly one selection tap. Do not repeat on the
                // 550ms polling cycle while Android updates the Spinner.
                regHpclTapSent = true
                tapNode(hpcl)
                log("HPCL tapped once; waiting for popup to update")
            } else {
                log("HPCL tap already sent — waiting, no repeat")
            }
            return
        }

        // Confirm selection only after the popup disappears and the normal
        // Regulator page is visible again.
        if (regMakePopupOpened) {
            if (NodeFinder.byTextContains(root, Selectors.Q_REG_AWARE) != null) {
                regMakeSelected = true
                regMakePopupOpened = false
                regHpclTapSent = false
                regPopupBackSent = false
                log("Regulator Make dropdown closed — HPCL selection confirmed")
            } else {
                log("Waiting for Regulator page after dropdown")
                return
            }
        }

        val answers = listOf(
            Selectors.Q_REG_AWARE to "Yes",
            Selectors.Q_REG_HPGAS to "Yes",
            Selectors.Q_REG_BACKEL to "Yes"
        )
        if (!ensureAnswers(root, answers)) return

        if (!regMakeSelected) {
            val sp = NodeFinder.chooseDropdown(root, Selectors.Q_REG_MAKE)
            if (sp != null) {
                reliableClick(sp, "reg_make_spinner")
                regMakePopupOpened = true
                regHpclTapSent = false
                regPopupBackSent = false
                log("Regulator Make dropdown opened")
            } else {
                log("Regulator Make dropdown not found")
            }
            return
        }

        if (!regFieldsFilled) {
            NodeFinder.setTextNearLabel(root, Selectors.LBL_BATCH, "Q")
            NodeFinder.setTextNearLabel(root, Selectors.LBL_SRNO, "A")
            regFieldsFilled = true
            log("Reg Batch/SrNo filled")
            return
        }

        if (!regulatorSaved) {
            if (reliableClick(root, Selectors.SAVE, "reg_save")) {
                regulatorSaved = true
                log("Regulator Save tapped")
            }
            return
        }

        if (reliableClick(root, Selectors.NEXT, "reg_next")) {
            regulatorSaved = false
            regMakeSelected = false
            regFieldsFilled = false
            hoseDateSet = false
            actionClickTried.clear()
            state = State.Hose
            log("→ Hose")
        }
    }

    private fun handleHose(root: AccessibilityNodeInfo) {
        if (!ensureAnswers(root, listOf(
                Selectors.Q_HOSE_FITTED to "Yes",
                Selectors.Q_HOSE_VALID to "Yes"
            ))) return

        if (!hoseDateSet) {
            val field = NodeFinder.findHoseValidityField(root)
            if (field != null) {
                reliableClick(field, "hose_date_field")
                state = State.HoseDate
                actionClickTried.clear()
                log("Opening date picker")
                return
            }
            swipe(800f, 1900f, 800f, 900f, 250)
            return
        }

        if (!ensureAnswers(root, listOf(
                Selectors.Q_HOSE_COVER to "Yes",
                Selectors.Q_HOSE_LENGTH to "Yes",
                Selectors.Q_HOSE_ROOM to "Yes",
                Selectors.Q_HOSE_CRACKS to "No",
                Selectors.Q_HOSE_CONCEAL to "No"
            ))) return

        if (NodeFinder.byTextContains(root, Selectors.Q_HOSE_CHANGE) == null) {
            swipe(800f, 1900f, 800f, 900f, 250)
            return
        }
        if (!ensureAnswers(root, listOf(Selectors.Q_HOSE_CHANGE to "No"))) return
        state = State.HoseEnd
    }

    private fun handleHoseDate(root: AccessibilityNodeInfo) {
        val yearList = NodeFinder.byId(root, Selectors.YEAR_LIST)
        if (yearList != null) {
            val y = NodeFinder.findFirst(yearList) {
                it.viewIdResourceName == Selectors.TEXT1 && NodeFinder.norm(it.text) == "2030"
            }
            if (y != null) {
                if (!year2030TapSent) {
                    // Use one real screen tap for the year row. Do not repeat
                    // on every 550ms poll if the picker has not updated yet.
                    year2030TapSent = true
                    tapNode(y)
                    log("Tapped year 2030 once — waiting for year list to close")
                } else {
                    log("Year 2030 tap already sent — waiting for picker update")
                }
                return
            } else {
                year2030TapSent = false
            }
            val r = Rect(); yearList.getBoundsInScreen(r)
            swipe(r.centerX().toFloat(), r.bottom - 100f, r.centerX().toFloat(), r.top + 100f, 300)
            return
        }
        val yearHdr = NodeFinder.byId(root, Selectors.YEAR_HDR)
        if (yearHdr != null) {
            if (NodeFinder.norm(yearHdr.text) == "2030") {
                reliableClick(root, Selectors.OK, "year_ok")
                log("Date OK — 2030 set")
            } else {
                year2030TapSent = false
                reliableClick(yearHdr, "year_hdr")
                log("Opening year list")
            }
            return
        }
        val field = NodeFinder.findHoseValidityField(root)
        if (field != null) {
            hoseDateSet = true
            year2030TapSent = false
            actionClickTried.clear()
            state = State.Hose
            log("Date picker closed — resume Hose")
        }
    }

    private fun handleHoseEnd(root: AccessibilityNodeInfo) {
        if (!hoseSaved) {
            if (reliableClick(root, Selectors.SAVE, "hose_save")) {
                hoseSaved = true
                log("Hose Save tapped")
            }
            return
        }
        if (reliableClick(root, Selectors.NEXT, "hose_next")) {
            hoseSaved = false
            actionClickTried.clear()
            state = State.Stove
            log("→ Stove")
        }
    }

    private fun handleStove(root: AccessibilityNodeInfo) {
        val answers = listOf(
            Selectors.Q_STOVE_TCONN to "No",
            Selectors.Q_STOVE_ABOVE to "Yes",
            Selectors.Q_STOVE_ISI to "Yes",
            Selectors.Q_STOVE_WORK to "Yes",
            Selectors.Q_STOVE_BLUE to "Yes"
        )
        if (!ensureAnswers(root, answers)) return

        if (!stoveTypeSet) {
            val sp = NodeFinder.chooseDropdown(root, Selectors.LBL_STOVE_TYPE)
            if (sp != null) {
                reliableClick(sp, "stove_spinner")
                state = State.StoveType
                log("Stove dropdown opened")
            }
            return
        }

        if (!stoveSaved) {
            if (reliableClick(root, Selectors.SAVE, "stove_save")) {
                stoveSaved = true
                log("Stove Save tapped")
            }
            return
        }

        if (reliableClick(root, Selectors.NEXT, "stove_next")) {
            stoveSaved = false
            stoveTypeSet = false
            actionClickTried.clear()
            state = State.General
            log("→ General")
        }
    }

    private fun handleStoveType(root: AccessibilityNodeInfo) {
        val item = NodeFinder.findDropdownItem(root, "Two Burner")
        if (item != null) {
            reliableClick(item, "stove_two_burner")
            stoveTypeSet = true
            actionClickTried.clear()
            state = State.Stove
            log("Two Burner selected")
        }
    }

    private fun handleGeneral(root: AccessibilityNodeInfo) {
        if (!generalLeakFilled) {
            if (NodeFinder.setTextNearLabel(root, Selectors.LBL_LEAK, "k")) {
                generalLeakFilled = true
                log("Leak field filled")
            }
        }
        val answers = listOf(
            Selectors.Q_GEN_MULTI to "No",
            Selectors.Q_GEN_KEROSENE to "No",
            Selectors.Q_GEN_FRIDGE to "Yes",
            Selectors.Q_GEN_FLAME to "No"
        )
        if (!ensureAnswers(root, answers)) return

        if (!generalSaved) {
            if (reliableClick(root, Selectors.SAVE, "gen_save")) {
                generalSaved = true
                log("General Save tapped")
            }
            return
        }

        if (reliableClick(root, Selectors.NEXT, "gen_next")) {
            generalSaved = false
            generalLeakFilled = false
            actionClickTried.clear()
            state = State.PersonalInfo
            log("→ Personal Info")
        }
    }

    private fun handlePersonal(root: AccessibilityNodeInfo) {
        // Personal data is private and must be entered and checked by the user.
        active = false
        log("PAUSED: Enter and verify personal details in HP Gas, then tap Resume after Personal Info.")
    }

    fun resumeAfterPersonalInfo() {
        state = State.UploadPhoto
        active = true
        actionClickTried.clear()
        startTick()
        log("Resumed after personal information")
    }

    private fun handlePersonalScroll(root: AccessibilityNodeInfo) {
        val save = NodeFinder.byId(root, Selectors.TXT_SAVE)
        if (save != null && save.isClickable && save.isEnabled) {
            reliableClick(save, "personal_save")
            personalFilled = false
            actionClickTried.clear()
            state = State.UploadPhoto
            log("Personal Save tapped → Upload Photo")
            return
        }
        if (scrollAttempts < 6) {
            scrollAttempts++
            swipe(800f, 2100f, 800f, 500f, 500)
            log("Scroll Personal ($scrollAttempts/6)")
        } else {
            log("ERROR: txtsave not visible after 6 scrolls")
            active = false
        }
    }

    private fun handleUploadPhoto(root: AccessibilityNodeInfo) {
        when (cameraStep) {
            0 -> {
                val b = NodeFinder.byId(root, Selectors.PHOTO1)
                if (b != null) { reliableClick(b, "photo1"); cameraStep = 1; state = State.CameraPhoto; log("Photo 1") }
            }
            1 -> {
                val b = NodeFinder.byId(root, Selectors.PHOTO2)
                if (b != null) { reliableClick(b, "photo2"); cameraStep = 2; state = State.CameraPhoto; log("Photo 2") }
            }
            2 -> {
                val b = NodeFinder.byId(root, Selectors.PHOTO3)
                if (b != null) { reliableClick(b, "photo3"); cameraStep = 3; state = State.CameraPhoto; log("Photo 3") }
            }
            3 -> {
                val b = NodeFinder.byId(root, Selectors.PHOTO4)
                if (b != null) { reliableClick(b, "photo4"); cameraStep = 4; state = State.CameraPhoto; log("Photo 4") }
            }
            4 -> {
                NodeFinder.byId(root, Selectors.ET_INSTR)?.let { NodeFinder.setText(it, "K") }
                actionClickTried.clear()
                state = State.Signature
                log("Instruction K set → Signature")
            }
        }
    }

    private fun handleCamera(root: AccessibilityNodeInfo) {
        if (cameraBusy) return
        val shutter = NodeFinder.byId(root, Selectors.SHUTTER)
        if (shutter != null) {
            cameraBusy = true
            reliableClick(shutter, "shutter_${cameraStep}")
            log("Shutter tapped")
            h.postDelayed({
                val r2 = svc.rootInActiveWindow
                if (r2 != null) {
                    val done = NodeFinder.byId(r2, Selectors.DONE)
                    if (done != null) {
                        reliableClick(done, "done_${cameraStep}")
                        log("Done tapped")
                    }
                }
                state = State.UploadPhoto
                actionClickTried.clear()
                h.postDelayed({ cameraBusy = false }, 800L)
            }, 1700L)
        }
    }

    private fun handleSignature(root: AccessibilityNodeInfo) {
        // A signature is a legal attestation; keep signing and final submission manual.
        active = false
        log("PAUSED: Complete the signature yourself in HP Gas. Review and submit manually.")
    }

    private fun handleSignatureCanvas(root: AccessibilityNodeInfo) {
        // Signature entry and confirmation are intentionally user-controlled.
        active = false
        log("PAUSED: Signature entry is manual. Review and submit the inspection yourself.")
    }

    private fun handleSubmit(root: AccessibilityNodeInfo) {
        val b = NodeFinder.byId(root, Selectors.SUBMIT)
        if (b != null) {
            reliableClick(b, "final_submit")
            cylinderSaved = false
            regulatorSaved = false
            hoseSaved = false
            hoseDateSet = false
            stoveSaved = false
            stoveTypeSet = false
            generalSaved = false
            generalLeakFilled = false
            regMakeSelected = false
            regFieldsFilled = false
            scrollAttempts = 0
            cameraStep = 0
            signatureSubmitted = false
            actionClickTried.clear()
            state = State.WaitList
            waitListStart = System.currentTimeMillis()
            log("Submitted — waiting for list")
        }
    }
}

class InspectionAccessibilityService : AccessibilityService() {
    lateinit var workflow: Workflow
        private set

    fun startWorkflow() {
        if (::workflow.isInitialized) workflow.startTick()
    }

    fun resumeAfterPersonalInfo() {
        if (::workflow.isInitialized) workflow.resumeAfterPersonalInfo()
    }

    override fun onServiceConnected() {
        workflow = Workflow(this)
        Workflow.serviceInstance = this
        // Do not start an inspection automatically when Accessibility is enabled.
        Workflow.active = false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!::workflow.isInitialized) return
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
                if (Workflow.active) {
                    Workflow.serviceInstance?.let { svc ->
                        svc.startWorkflow()
                    }
                }
                status.text = "Active: ${Workflow.active}"
            }
        }
        val btnResume = Button(this).apply {
            text = "3. Resume after Personal Info"
            setOnClickListener {
                Workflow.serviceInstance?.let { service ->
                    service.resumeAfterPersonalInfo()
                }
                status.text = "Active: ${Workflow.active}"
            }
        }
        status = TextView(this).apply {
            text = "Enable HP Inspection in Accessibility, then Start"
            setPadding(0, 32, 0, 0)
        }
        ll.addView(btnSettings); ll.addView(btnToggle); ll.addView(btnResume); ll.addView(status)
        setContentView(ll)

        h.postDelayed(object : Runnable {
            override fun run() {
                status.text = "Active: ${Workflow.active}\n${Workflow.lastLog}"
                h.postDelayed(this, 500)
            }
        }, 500)
    }
}
