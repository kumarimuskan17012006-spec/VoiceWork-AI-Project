package com.example.localization

import com.example.data.RegistrationStep
import com.example.data.UserRole
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val bcp47: String,
    val nativeLabel: String,
    val englishLabel: String
) {
    HINDI(
        code = "hi",
        bcp47 = "hi-IN",
        nativeLabel = "हिंदी",
        englishLabel = "Hindi"
    ),
    BHOJPURI(
        code = "bho",
        bcp47 = "hi-IN",
        nativeLabel = "भोजपुरी",
        englishLabel = "Bhojpuri"
    ),
    ENGLISH(
        code = "en",
        bcp47 = "en-IN",
        nativeLabel = "English",
        englishLabel = "English"
    );

    fun toLocale(): Locale = Locale.forLanguageTag(bcp47)

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: HINDI
    }
}

/**
 * Architecture registry prepared for Indian languages (Hindi, Bhojpuri, English active first).
 */
data class IndianLanguageDescriptor(
    val code: String,
    val bcp47: String,
    val nativeName: String,
    val activeInCurrentBuild: Boolean
)

object ScheduledIndianLanguageRegistry {
    val languages: List<IndianLanguageDescriptor> = listOf(
        IndianLanguageDescriptor("hi", "hi-IN", "हिंदी", true),
        IndianLanguageDescriptor("bho", "hi-IN", "भोजपुरी", true),
        IndianLanguageDescriptor("en", "en-IN", "English", true),
        IndianLanguageDescriptor("bn", "bn-IN", "বাংলা", false),
        IndianLanguageDescriptor("te", "te-IN", "తెలుగు", false),
        IndianLanguageDescriptor("mr", "mr-IN", "मराठी", false),
        IndianLanguageDescriptor("ta", "ta-IN", "தமிழ்", false),
        IndianLanguageDescriptor("ur", "ur-IN", "اردو", false),
        IndianLanguageDescriptor("gu", "gu-IN", "ગુજરાતી", false),
        IndianLanguageDescriptor("kn", "kn-IN", "ಕನ್ನಡ", false),
        IndianLanguageDescriptor("ml", "ml-IN", "മലയാളം", false),
        IndianLanguageDescriptor("or", "or-IN", "ଓଡ଼ିଆ", false),
        IndianLanguageDescriptor("pa", "pa-IN", "ਪੰਜਾਬੀ", false),
        IndianLanguageDescriptor("as", "as-IN", "অসমীয়া", false),
        IndianLanguageDescriptor("mai", "mai-IN", "मैथिली", false),
        IndianLanguageDescriptor("sat", "sat-IN", "ᱥᱟᱱᱛᱟᱲᱤ", false),
        IndianLanguageDescriptor("ks", "ks-IN", "کٲشُر", false),
        IndianLanguageDescriptor("ne", "ne-IN", "नेपाली", false),
        IndianLanguageDescriptor("sd", "sd-IN", "سنڌي", false),
        IndianLanguageDescriptor("kok", "kok-IN", "कोंकणी", false),
        IndianLanguageDescriptor("doi", "doi-IN", "डोगरी", false),
        IndianLanguageDescriptor("mni", "mni-IN", "ꯃꯩꯇꯩꯂꯣꯟ", false),
        IndianLanguageDescriptor("brx", "brx-IN", "बड़ो", false),
        IndianLanguageDescriptor("sa", "sa-IN", "संस्कृतम्", false)
    )
}

data class LocalizedCopy(
    val brandTitle: String,
    val welcomeHeadline: String,
    val welcomeSubtext: String,
    val autoLanguageBadge: String,
    val noGmailRequiredChip: String,
    val workerTitle: String,
    val workerSubtitle: String,
    val employerTitle: String,
    val employerSubtitle: String,
    val voiceJobSearchButton: String,
    val voiceJobSearchSubtitle: String,
    val mobileRegisterButton: String,
    val postJobButton: String,
    val cloudSyncButton: String,
    val cloudSyncedLabel: String,
    val tapMicToStart: String,
    val listeningNow: String,
    val understandingVoice: String,
    val speakingGuide: String,
    val registrationTitle: String,
    val stepProgressTemplate: (Int, Int) -> String,
    val listenAgain: String,
    val youSaidLabel: String,
    val aiReplyLabel: String,
    val micPermissionNeeded: String,
    val grantMicButton: String,
    val openSettingsLabel: String,
    val startListeningLabel: String,
    val stopListeningLabel: String,
    val retryListeningLabel: String,
    val initializingMicLabel: String,
    val recognizedSpeechLabel: String,
    val transcribingAudioLabel: String,
    val searchWithRecognizedSpeechButton: String,
    val manualInputHint: String,
    val postJobVoiceHint: String,
    val typeInsteadHint: String,
    val voiceInputSheetTitle: String,
    val voiceInputFieldHint: String,
    val sendVoiceTextButton: String,
    val confirmTitle: String,
    val confirmSubtitle: String,
    val listenFullProfile: String,
    val tapFieldToReRecord: String,
    val confirmAndSave: String,
    val savingProfile: String,
    val savedProfilesTitle: String,
    val savedProfilesButton: String,
    val noSavedProfilesYet: String,
    val startNewRegistration: String,
    val profileSavedBanner: String,
    val deleteProfile: String,
    val signOutLabel: String,
    val backLabel: String,
    // Mobile Number Registration & Login
    val mobileLoginTitle: String,
    val mobileLoginSubtitle: String,
    val workerLoginTab: String,
    val employerLoginTab: String,
    val nameFieldLabel: String,
    val phoneFieldLabel: String,
    val villageFieldLabel: String,
    val skillsOptionalLabel: String,
    val demoModeBadge: String,
    val otpFutureNote: String,
    val registerDemoButton: String,
    val orRegisterByVoice: String,
    val employerCloudLoginButton: String,
    // Voice Job Search & Employer Post Job
    val jobSearchTitle: String,
    val jobSearchPrompt: String,
    val employerPostedJobsHeading: String,
    val aiJobMatchesHeading: String,
    val noSearchYetHint: String,
    val postJobTitle: String,
    val jobTitleLabel: String,
    val dailyWageLabel: String,
    val jobDescLabel: String,
    val publishJobButton: String,
    val jobPostedSuccess: String,
    val stepLabel: (RegistrationStep) -> String,
    val stepQuestion: (RegistrationStep, UserRole) -> String,
    val samplePhrases: (RegistrationStep) -> List<String>,
    val welcomeVoiceGreeting: String,
    val roleDisplay: (UserRole) -> String
)

object VoiceWorkStrings {
    fun forLanguage(language: AppLanguage): LocalizedCopy = when (language) {
        AppLanguage.HINDI -> HindiCopy
        AppLanguage.BHOJPURI -> BhojpuriCopy
        AppLanguage.ENGLISH -> EnglishCopy
    }

    private val HindiCopy = LocalizedCopy(
        brandTitle = "VoiceWork AI",
        welcomeHeadline = "अपनी भाषा में बोलिए, काम पाइए।",
        welcomeSubtext = "बिना Gmail के इस्तेमाल करें — हिंदी या भोजपुरी में बोलें, रजिस्टर करें और काम खोजें।",
        autoLanguageBadge = "भाषा: हिंदी",
        noGmailRequiredChip = "कामगारों के लिए Gmail ज़रूरी नहीं",
        workerTitle = "कामगार लॉगिन",
        workerSubtitle = "मोबाइल नंबर या आवाज़ से तुरंत जुड़ें",
        employerTitle = "नियोक्ता लॉगिन",
        employerSubtitle = "काम पोस्ट करें या कामगार खोजें",
        voiceJobSearchButton = "बोलकर काम खोजें",
        voiceJobSearchSubtitle = "हिंदी या भोजपुरी में बोलें और अपने पास का काम पाएं",
        mobileRegisterButton = "मोबाइल नंबर से रजिस्ट्रेशन",
        postJobButton = "नया काम पोस्ट करें",
        cloudSyncButton = "Firebase क्लाउड सिंक",
        cloudSyncedLabel = "Firebase सिंक चालू",
        tapMicToStart = "बोलकर रजिस्ट्रेशन के लिए माइक दबाएं",
        listeningNow = "सुन रहे हैं... बोलिए",
        understandingVoice = "AI आपकी बात समझ रहा है...",
        speakingGuide = "सवाल बोल रहे हैं...",
        registrationTitle = "आवाज़ से रजिस्ट्रेशन",
        stepProgressTemplate = { current, total -> "सवाल $current / $total" },
        listenAgain = "दोबारा सुनें",
        youSaidLabel = "आपने बोला",
        aiReplyLabel = "VoiceWork AI",
        micPermissionNeeded = "आवाज़ सुनने के लिए माइक की अनुमति दें",
        grantMicButton = "माइक चालू करें",
        openSettingsLabel = "माइक सेटिंग्स खोलें",
        startListeningLabel = "सुनना शुरू करें",
        stopListeningLabel = "सुनना बंद करें",
        retryListeningLabel = "फिर से बोलें",
        initializingMicLabel = "माइक चालू हो रहा है...",
        recognizedSpeechLabel = "पहचानी गई आवाज़",
        transcribingAudioLabel = "रिकॉर्ड की गई आवाज़ को टेक्स्ट में बदल रहे हैं...",
        searchWithRecognizedSpeechButton = "इस आवाज़ से काम खोजें",
        manualInputHint = "या यहाँ लिखकर जवाब भेजें...",
        postJobVoiceHint = "बोलकर काम की जानकारी भरें (जैसे: पटना में राजमिस्त्री चाहिए, ₹750/दिन)",
        typeInsteadHint = "उदाहरण चुनें या नीचे लिखें",
        voiceInputSheetTitle = "आवाज़ का जवाब लिखें या चुनें",
        voiceInputFieldHint = "हिंदी, भोजपुरी या English में लिखें...",
        sendVoiceTextButton = "AI को भेजें",
        confirmTitle = "अपनी जानकारी जांचें",
        confirmSubtitle = "किसी जानकारी को बदलने के लिए उस पर टैप करें और दोबारा बोलें।",
        listenFullProfile = "पूरी प्रोफ़ाइल सुनें",
        tapFieldToReRecord = "बदलने के लिए टैप करें",
        confirmAndSave = "पुष्टि करें और सेव करें",
        savingProfile = "प्रोफ़ाइल सेव हो रही है...",
        savedProfilesTitle = "सेव की गई प्रोफ़ाइल",
        savedProfilesButton = "प्रोफ़ाइल",
        noSavedProfilesYet = "अभी कोई प्रोफ़ाइल सेव नहीं है। माइक दबाकर या मोबाइल नंबर से शुरू करें।",
        startNewRegistration = "नया रजिस्ट्रेशन करें",
        profileSavedBanner = "आपकी प्रोफ़ाइल सुरक्षित रूप से सेव हो गई है!",
        deleteProfile = "हटाएं",
        signOutLabel = "लॉग आउट",
        backLabel = "पीछे जाएं",
        mobileLoginTitle = "मोबाइल नंबर रजिस्ट्रेशन",
        mobileLoginSubtitle = "बिना Gmail या SMS OTP के तुरंत शुरू करें",
        workerLoginTab = "कामगार (Worker)",
        employerLoginTab = "नियोक्ता (Employer)",
        nameFieldLabel = "पूरा नाम",
        phoneFieldLabel = "मोबाइल नंबर (10 अंक)",
        villageFieldLabel = "गाँव या शहर",
        skillsOptionalLabel = "काम की श्रेणी और हुनर (वैकल्पिक)",
        demoModeBadge = "डेमो मोड • बिना OTP तुरंत रजिस्ट्रेशन",
        otpFutureNote = "सुरक्षित पब्लिक लॉन्च के लिए फ़ोन OTP सत्यापन भविष्य में वैकल्पिक रूप से उपलब्ध रहेगा।",
        registerDemoButton = "तुरंत रजिस्टर और लॉगिन करें",
        orRegisterByVoice = "या आवाज़ से रजिस्ट्रेशन करें",
        employerCloudLoginButton = "Firebase में सेव के लिए Google कनेक्ट करें (वैकल्पिक)",
        jobSearchTitle = "बोलकर काम खोजें",
        jobSearchPrompt = "माइक दबाकर बताएं — आपको कौन-सा काम और किस गाँव/शहर में चाहिए?",
        employerPostedJobsHeading = "नियोक्ताओं द्वारा पोस्ट किए गए काम",
        aiJobMatchesHeading = "VoiceWork AI काम के सुझाव",
        noSearchYetHint = "उदाहरण बोलें: \"मुझे पटना में मजदूरी का काम चाहिए।\" या \"हमरा छपरा में राजमिस्त्री के काम चाहीं\"",
        postJobTitle = "नया काम पोस्ट करें",
        jobTitleLabel = "काम की श्रेणी (जैसे राजमिस्त्री, मजदूरी, बिजली मिस्त्री)",
        dailyWageLabel = "दैनिक मजदूरी (जैसे ₹650/दिन)",
        jobDescLabel = "काम का विवरण, अनुभव और समय",
        publishJobButton = "काम पोस्ट करें",
        jobPostedSuccess = "काम सफलतापूर्वक पोस्ट हो गया है!",
        stepLabel = { step ->
            when (step) {
                RegistrationStep.NAME -> "पूरा नाम"
                RegistrationStep.VILLAGE -> "स्थान (गाँव / शहर)"
                RegistrationStep.PHONE -> "मोबाइल नंबर"
                RegistrationStep.SKILLS -> "काम की श्रेणी और हुनर"
                RegistrationStep.AVAILABILITY -> "अनुभव और उपलब्धता"
            }
        },
        stepQuestion = { step, role ->
            when (step) {
                RegistrationStep.NAME -> "नमस्ते! आपका पूरा नाम क्या है?"
                RegistrationStep.VILLAGE -> "आप किस गाँव या शहर से हैं?"
                RegistrationStep.PHONE -> "आपका मोबाइल फ़ोन नंबर क्या है?"
                RegistrationStep.SKILLS -> if (role == UserRole.WORKER) {
                    "आप किस श्रेणी का काम और कौन-सा हुनर जानते हैं? जैसे राजमिस्त्री, मजदूरी, बिजली मिस्त्री या ड्राइवर।"
                } else {
                    "आपको किस श्रेणी के काम के लिए कामगार चाहिए?"
                }
                RegistrationStep.AVAILABILITY -> "आपका काम का अनुभव कितना है और आप कब से काम के लिए उपलब्ध हैं?"
            }
        },
        samplePhrases = { step ->
            when (step) {
                RegistrationStep.NAME -> listOf("मेरा नाम रमेश कुमार है", "हमार नाम राजू यादव ह", "My name is Ramesh")
                RegistrationStep.VILLAGE -> listOf("मैं रामपुर गाँव से हूँ", "हम छपरा गाँव से बानी", "I am from Rampur")
                RegistrationStep.PHONE -> listOf("मेरा नंबर 9876543210 है", "हमार नंबर 9876543210 ह", "9876543210")
                RegistrationStep.SKILLS -> listOf("मैं बिजली मिस्त्री और प्लंबर हूँ", "हम राजमिस्त्री के काम जानेनी", "Electrician and Plumber")
                RegistrationStep.AVAILABILITY -> listOf("मैं तुरंत काम के लिए तैयार हूँ", "हम कल सुबह से तैयार बानी", "Available immediately")
            }
        },
        welcomeVoiceGreeting = "नमस्ते! VoiceWork AI में आपका स्वागत है। अपनी भाषा में बोलिए, काम पाइए। बिना Gmail के शुरू करने के लिए नीचे बड़ा माइक बटन दबाएं।",
        roleDisplay = { role -> if (role == UserRole.WORKER) "कामगार" else "नियोक्ता" }
    )

    private val BhojpuriCopy = LocalizedCopy(
        brandTitle = "VoiceWork AI",
        welcomeHeadline = "आपन भाषा में बोलीं, काम पाईं।",
        welcomeSubtext = "बिना Gmail के इस्तेमाल करीं — भोजपुरी भा हिंदी में बोलीं, रजिस्ट्रेशन करीं आ काम खोजीं।",
        autoLanguageBadge = "भाषा: भोजपुरी",
        noGmailRequiredChip = "मजदूर भा कामगार खातिर Gmail जरूरी नइखे",
        workerTitle = "कामगार लॉगिन",
        workerSubtitle = "मोबाइल नंबर भा आवाज़ से तुरंत जुड़ीं",
        employerTitle = "नियोक्ता लॉगिन",
        employerSubtitle = "काम डालीं भा कामगार खोजीं",
        voiceJobSearchButton = "बोलके काम खोजीं",
        voiceJobSearchSubtitle = "भोजपुरी भा हिंदी में बोलीं आ नजदीक के काम पाईं",
        mobileRegisterButton = "मोबाइल नंबर से रजिस्ट्रेशन",
        postJobButton = "नया काम डालीं",
        cloudSyncButton = "Firebase क्लाउड सिंक",
        cloudSyncedLabel = "Firebase सिंक चालू बा",
        tapMicToStart = "बोलके रजिस्ट्रेशन खातिर माइक दबाईं",
        listeningNow = "सुनत बानी... बोलीं",
        understandingVoice = "AI रउआ बात समझ रहल बा...",
        speakingGuide = "सवाल बोल रहल बानी...",
        registrationTitle = "आवाज़ से रजिस्ट्रेशन",
        stepProgressTemplate = { current, total -> "सवाल $current / $total" },
        listenAgain = "फेर से सुनीं",
        youSaidLabel = "रउआ बोलनी",
        aiReplyLabel = "VoiceWork AI",
        micPermissionNeeded = "आवाज़ सुने खातिर माइक के अनुमति दीं",
        grantMicButton = "माइक चालू करीं",
        openSettingsLabel = "माइक सेटिंग्स खोलीं",
        startListeningLabel = "सुनल शुरू करीं",
        stopListeningLabel = "सुनल बंद करीं",
        retryListeningLabel = "फेर से बोलीं",
        initializingMicLabel = "माइक चालू हो रहल बा...",
        recognizedSpeechLabel = "सुनाल आवाज़",
        transcribingAudioLabel = "रिकॉर्ड आवाज़ के टेक्स्ट में बदलत बानी...",
        searchWithRecognizedSpeechButton = "एह आवाज़ से काम खोजीं",
        manualInputHint = "भा इहाँ लिखके जवाब भेजीं...",
        postJobVoiceHint = "बोलके काम के जानकारी भरीं (जइसे: पटना में राजमिस्त्री चाहीं, ₹750/दिन)",
        typeInsteadHint = "उदाहरण चुनीं भा नीचे लिखीं",
        voiceInputSheetTitle = "आवाज़ के जवाब लिखीं भा चुनीं",
        voiceInputFieldHint = "भोजपुरी, हिंदी भा English में लिखीं...",
        sendVoiceTextButton = "AI के भेजीं",
        confirmTitle = "आपन जानकारी जाँचीं",
        confirmSubtitle = "कवनो जानकारी बदले खातिर ओह पर टैप करीं आ फेर से बोलीं।",
        listenFullProfile = "पूरा प्रोफ़ाइल सुनीं",
        tapFieldToReRecord = "बदले खातिर टैप करीं",
        confirmAndSave = "पुष्टि करीं आ सेव करीं",
        savingProfile = "प्रोफ़ाइल सेव हो रहल बा...",
        savedProfilesTitle = "सेव भइल प्रोफ़ाइल",
        savedProfilesButton = "प्रोफ़ाइल",
        noSavedProfilesYet = "अबहीं कवनो प्रोफ़ाइल सेव नइखे। माइक दबाईं भा मोबाइल नंबर से शुरू करीं।",
        startNewRegistration = "नया रजिस्ट्रेशन करीं",
        profileSavedBanner = "रउआ प्रोफ़ाइल सुरक्षित सेव हो गइल बा!",
        deleteProfile = "हटाईं",
        signOutLabel = "लॉग आउट",
        backLabel = "पाछे जाईं",
        mobileLoginTitle = "मोबाइल नंबर रजिस्ट्रेशन",
        mobileLoginSubtitle = "बिना Gmail भा SMS OTP के तुरंत शुरू करीं",
        workerLoginTab = "कामगार (Worker)",
        employerLoginTab = "नियोक्ता (Employer)",
        nameFieldLabel = "पूरा नाम",
        phoneFieldLabel = "मोबाइल नंबर (10 अंक)",
        villageFieldLabel = "गाँव भा शहर",
        skillsOptionalLabel = "काम के श्रेणी आ हुनर (जरूरी नइखे)",
        demoModeBadge = "डेमो मोड • बिना OTP तुरंत रजिस्ट्रेशन",
        otpFutureNote = "पब्लिक लॉन्च खातिर फ़ोन OTP सत्यापन आगे चलके वैकल्पिक रूप से जुड़ जाई।",
        registerDemoButton = "तुरंत रजिस्टर आ लॉगिन करीं",
        orRegisterByVoice = "भा आवाज़ से रजिस्ट्रेशन करीं",
        employerCloudLoginButton = "Firebase में सेव खातिर Google जोड़ीं (वैकल्पिक)",
        jobSearchTitle = "बोलके काम खोजीं",
        jobSearchPrompt = "माइक दबाके बताईं — रउआ कवन काम आ कवन गाँव-शहर में चाहीं?",
        employerPostedJobsHeading = "नियोक्ता लोग के डालल काम",
        aiJobMatchesHeading = "VoiceWork AI के काम के सुझाव",
        noSearchYetHint = "अइसे बोलीं: \"हमरा छपरा में राजमिस्त्री के काम चाहीं\" भा \"मुझे पटना में मजदूरी का काम चाहिए।\"",
        postJobTitle = "नया काम डालीं",
        jobTitleLabel = "काम के श्रेणी (जइसे राजमिस्त्री, मजदूरी, बिजली मिस्त्री)",
        dailyWageLabel = "रोज के मजदूरी (जइसे ₹650/दिन)",
        jobDescLabel = "काम के जानकारी, अनुभव आ समय",
        publishJobButton = "काम पोस्ट करीं",
        jobPostedSuccess = "काम बढ़िया से पोस्ट हो गइल बा!",
        stepLabel = { step ->
            when (step) {
                RegistrationStep.NAME -> "पूरा नाम"
                RegistrationStep.VILLAGE -> "जगह (गाँव / शहर)"
                RegistrationStep.PHONE -> "मोबाइल नंबर"
                RegistrationStep.SKILLS -> "काम के श्रेणी आ हुनर"
                RegistrationStep.AVAILABILITY -> "अनुभव आ उपलब्धता"
            }
        },
        stepQuestion = { step, role ->
            when (step) {
                RegistrationStep.NAME -> "प्रणाम! रउआ के पूरा नाम का ह?"
                RegistrationStep.VILLAGE -> "रउआ कवन गाँव भा शहर से बानी?"
                RegistrationStep.PHONE -> "रउआ के मोबाइल फ़ोन नंबर का ह?"
                RegistrationStep.SKILLS -> if (role == UserRole.WORKER) {
                    "रउआ कवन श्रेणी के काम आ हुनर जानेनी? जइसे राजमिस्त्री, मजदूरी, बिजली मिस्त्री भा ड्राइवर।"
                } else {
                    "रउआ के कवन श्रेणी के काम खातिर कामगार चाहीं?"
                }
                RegistrationStep.AVAILABILITY -> "रउआ के काम के अनुभव कतना बा आ कब से काम खातिर तैयार बानी?"
            }
        },
        samplePhrases = { step ->
            when (step) {
                RegistrationStep.NAME -> listOf("हमार नाम राजू यादव ह", "मेरा नाम रमेश कुमार है", "My name is Raju")
                RegistrationStep.VILLAGE -> listOf("हम छपरा गाँव से बानी", "मैं बलिया से हूँ", "I live in Chhapra")
                RegistrationStep.PHONE -> listOf("हमार नंबर 9876543210 ह", "मेरा नंबर 9876543210 है", "9876543210")
                RegistrationStep.SKILLS -> listOf("हम राजमिस्त्री आ बिजली के काम जानेनी", "मैं ड्राइवर हूँ", "Mason and Electrician")
                RegistrationStep.AVAILABILITY -> listOf("हम तुरंत काम करे खातिर तैयार बानी", "कल सुबह से उपलब्ध हूँ", "Available now")
            }
        },
        welcomeVoiceGreeting = "प्रणाम! VoiceWork AI में रउआ स्वागत बा। आपन भाषा में बोलीं, काम पाईं। शुरू करे खातिर नीचे बड़का माइक बटन दबाईं।",
        roleDisplay = { role -> if (role == UserRole.WORKER) "कामगार" else "नियोक्ता" }
    )

    private val EnglishCopy = LocalizedCopy(
        brandTitle = "VoiceWork AI",
        welcomeHeadline = "Speak in your language, find work.",
        welcomeSubtext = "No Gmail needed for workers — register with your mobile number or speak in Hindi, Bhojpuri, or English.",
        autoLanguageBadge = "Language: English",
        noGmailRequiredChip = "No Gmail required for workers",
        workerTitle = "Worker Login",
        workerSubtitle = "Register with mobile number or voice",
        employerTitle = "Employer Login",
        employerSubtitle = "Post jobs or find local workers",
        voiceJobSearchButton = "Search Jobs by Voice",
        voiceJobSearchSubtitle = "Speak in Hindi, Bhojpuri, or English to find nearby work",
        mobileRegisterButton = "Mobile Number Registration",
        postJobButton = "Post a Job",
        cloudSyncButton = "Firebase Cloud Sync",
        cloudSyncedLabel = "Firebase Synced",
        tapMicToStart = "Tap microphone for Voice Registration",
        listeningNow = "Listening... Speak now",
        understandingVoice = "AI is understanding your voice...",
        speakingGuide = "Speaking question...",
        registrationTitle = "Voice Registration",
        stepProgressTemplate = { current, total -> "Question $current of $total" },
        listenAgain = "Listen Again",
        youSaidLabel = "You said",
        aiReplyLabel = "VoiceWork AI",
        micPermissionNeeded = "Allow microphone access to use voice",
        grantMicButton = "Enable Microphone",
        openSettingsLabel = "Open Mic Settings",
        startListeningLabel = "Start Listening",
        stopListeningLabel = "Stop Listening",
        retryListeningLabel = "Retry",
        initializingMicLabel = "Opening microphone...",
        recognizedSpeechLabel = "Recognized Speech",
        transcribingAudioLabel = "Transcribing recorded audio...",
        searchWithRecognizedSpeechButton = "Search Jobs with This Speech",
        manualInputHint = "Or type your answer here...",
        postJobVoiceHint = "Speak job details (e.g. Need mason in Patna, ₹750/day)",
        typeInsteadHint = "Choose sample phrase or type",
        voiceInputSheetTitle = "Speak or enter your phrase",
        voiceInputFieldHint = "Type in Hindi, Bhojpuri, or English...",
        sendVoiceTextButton = "Send to AI",
        confirmTitle = "Confirm Your Profile",
        confirmSubtitle = "Tap any detail below to re-record it by voice, or listen to your profile.",
        listenFullProfile = "Listen to Profile",
        tapFieldToReRecord = "Tap to re-record",
        confirmAndSave = "Confirm & Save Profile",
        savingProfile = "Saving profile...",
        savedProfilesTitle = "Saved Profiles",
        savedProfilesButton = "Profiles",
        noSavedProfilesYet = "No saved profiles yet. Use the microphone or mobile registration to begin.",
        startNewRegistration = "New Voice Registration",
        profileSavedBanner = "Your profile has been saved safely!",
        deleteProfile = "Delete",
        signOutLabel = "Sign out",
        backLabel = "Back",
        mobileLoginTitle = "Mobile Number Registration",
        mobileLoginSubtitle = "Instant demo registration without Gmail or paid SMS OTP",
        workerLoginTab = "Worker",
        employerLoginTab = "Employer",
        nameFieldLabel = "Full Name",
        phoneFieldLabel = "Mobile Number (10 digits)",
        villageFieldLabel = "Location (Village / City)",
        skillsOptionalLabel = "Job Category & Skills (optional)",
        demoModeBadge = "Demo Mode • Instant Registration Without OTP",
        otpFutureNote = "Phone OTP verification is kept as an optional future feature for secure public launch.",
        registerDemoButton = "Register & Continue",
        orRegisterByVoice = "Or Register by Voice",
        employerCloudLoginButton = "Connect Google for Firebase Cloud Sync (Optional)",
        jobSearchTitle = "Voice Job Search",
        jobSearchPrompt = "Tap Start, say what work you need and your city/village, then tap Stop.",
        employerPostedJobsHeading = "Employer Posted Jobs",
        aiJobMatchesHeading = "VoiceWork AI Job Matches",
        noSearchYetHint = "Try saying: \"मुझे पटना में मजदूरी का काम चाहिए।\" or \"Need mason work in Patna\"",
        postJobTitle = "Post a Local Job",
        jobTitleLabel = "Job Category / Title (e.g. Mason, Electrician)",
        dailyWageLabel = "Daily Wage (e.g. ₹650/day)",
        jobDescLabel = "Work Details, Experience & Timings",
        publishJobButton = "Post Job",
        jobPostedSuccess = "Job posted successfully!",
        stepLabel = { step ->
            when (step) {
                RegistrationStep.NAME -> "Full Name"
                RegistrationStep.VILLAGE -> "Location (Village / City)"
                RegistrationStep.PHONE -> "Mobile Number"
                RegistrationStep.SKILLS -> "Job Category & Skills"
                RegistrationStep.AVAILABILITY -> "Experience & Availability"
            }
        },
        stepQuestion = { step, role ->
            when (step) {
                RegistrationStep.NAME -> "Hello! What is your full name?"
                RegistrationStep.VILLAGE -> "Which village, town, or city are you from?"
                RegistrationStep.PHONE -> "What is your mobile phone number?"
                RegistrationStep.SKILLS -> if (role == UserRole.WORKER) {
                    "What job category and skills do you know? For example mason, labor, electrician, or driver."
                } else {
                    "What job category or skills do you need workers for?"
                }
                RegistrationStep.AVAILABILITY -> "How much work experience do you have and when are you available?"
            }
        },
        samplePhrases = { step ->
            when (step) {
                RegistrationStep.NAME -> listOf("My name is Sunita Devi", "हमार नाम सुनीता देवी ह", "मेरा नाम सुनीता देवी है")
                RegistrationStep.VILLAGE -> listOf("I live in Sitapur village", "हम छपरा गाँव से बानी", "मैं रामपुर से हूँ")
                RegistrationStep.PHONE -> listOf("My number is 9876543210", "हमार नंबर 9876543210 ह", "9876543210")
                RegistrationStep.SKILLS -> listOf("Tailoring and handicrafts", "हम सिलाई के काम जानेनी", "बिजली मिस्त्री")
                RegistrationStep.AVAILABILITY -> listOf("Available from tomorrow morning", "हम तुरंत तैयार बानी", "तुरंत उपलब्ध")
            }
        },
        welcomeVoiceGreeting = "Welcome to VoiceWork AI. Speak in Hindi, Bhojpuri, or English to register or find work without needing a Gmail account.",
        roleDisplay = { role -> if (role == UserRole.WORKER) "Worker" else "Employer" }
    )
}
