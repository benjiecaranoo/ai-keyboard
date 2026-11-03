# Custom AI Keyboard for Android 📱✨

An Android Input Method Editor (IME) Keyboard app with full feature parity to the `custom-ai-writer` Chrome extension. Powered by **Agnes AI** & **MiniMax** to provide Grammarly-style grammar fixing, tone rewriting, and text generation directly inside **any Android application** (WhatsApp, Telegram, Gmail, Samsung Notes, Slack, Chrome, etc.).

---

## 🌟 Key Features Replicated from `custom-ai-writer`

| Feature | Chrome Extension (`custom-ai-writer`) | Android App (`custom-ai-keyboard`) |
| :--- | :--- | :--- |
| **Scope** | Web browser pages only | **System-wide** (Works in ANY Android App) |
| **Supported AI Engines** | Agnes AI & MiniMax | Agnes AI (`apihub.agnes-ai.com`) & MiniMax (`api.minimax.io`) |
| **Reasoning Model Support**| Strips `<think>...</think>` tags | Strips `<think>...</think>` tags automatically |
| **✨ Fix** | Grammar, spelling, punctuation fixes | 1-tap grammar & spelling fix |
| **💼 Pro** | Polished, professional tone | 1-tap professional tone rewrite |
| **✂️ Shorter** | Concise, direct, punchy text | 1-tap condensation rewrite |
| **🤝 Friendly** | Warm, approachable tone | 1-tap friendly tone rewrite |
| **✍️ Ask** | Custom instruction & generation | Inline custom prompt bar & generation |
| **Preview & Replacement** | Shadow DOM suggestion widget with Accept/Retry | Expandable Suggestion Card with Accept (✓), Retry (🔄), Copy (📋), Dismiss (✕) |
| **Keyboard Integration** | N/A (DOM overlay) | Full QWERTY software keyboard + 1-tap IME switch key (🌐) |

---

## 📁 Project Architecture

```
custom-ai-keyboard/
├── app/
│   ├── src/
│   │   └── main/
│   │       ├── AndroidManifest.xml              # IME service & launcher declaration
│   │       ├── java/com/customai/keyboard/
│   │       │   ├── ai/
│   │       │   │   ├── AIConfig.kt              # Endpoints, default models, mode prompts
│   │       │   │   └── AIService.kt             # OkHttp async client with reasoning cleaner
│   │       │   ├── data/
│   │       │   │   └── PreferencesManager.kt    # SharedPreferences for API keys & settings
│   │       │   ├── service/
│   │       │   │   └── AIInputMethodService.kt  # Android IME, InputConnection, AI Toolbar
│   │       │   └── ui/
│   │       │       └── MainActivity.kt          # Setup wizard, provider settings & test pad
│   │       └── res/
│   │           ├── layout/
│   │           │   ├── activity_main.xml        # Setup & configuration screen
│   │           │   └── keyboard_view.xml        # AI bar, suggestion card, and keyboard keys
│   │           ├── values/
│   │           │   ├── colors.xml               # Catppuccin-inspired dark theme palette
│   │           │   ├── strings.xml              # Mode labels, prompts, status messages
│   │           │   └── themes.xml               # Material 3 application theme
│   │           └── xml/
│   │               └── method.xml               # Android Input Method subtype specification
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

---

## 🚀 Getting Started

### Prerequisites
- **Android Studio** (Hedgehog, Iguana, Jellyfish, or newer)
- **Android SDK** API 24 (Android 7.0) or higher
- An **Agnes AI** API key or a **MiniMax** API key

### Building & Running
1. Open **Android Studio**.
2. Select **File > Open...** and navigate to:
   ```
   c:\Users\Benjie\Downloads\custom-ai-keyboard
   ```
3. Let Gradle sync project dependencies.
4. Connect an Android device (via USB with USB Debugging enabled) or start an Android Emulator.
5. Click **Run > Run 'app'** (or press `Shift + F10`).

Alternatively, build from command line:
```bash
./gradlew assembleDebug
# Install to connected device:
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## ⚙️ Setup & Activation

1. **Launch the App**: Open **Custom AI Keyboard** from your phone's home screen or app drawer.
2. **Step 1 - Enable Keyboard**: Tap **1. Enable Keyboard in Settings** and toggle **Custom AI Keyboard** ON.
3. **Step 2 - Select Keyboard**: Tap **2. Select as Current Keyboard** and choose **Custom AI Keyboard**.
4. **Step 3 - Set API Keys**:
   - Select your preferred active provider: **⚡ Agnes AI** or **🧠 MiniMax**.
   - Paste your API key (`sk-...` or Bearer Token).
   - Tap **Save Settings**.
5. **Test in Sandbox**: Scroll down to the **Interactive Test Sandbox** at the bottom of the screen, tap the text box, and try the AI features immediately!

---

## ⌨️ How to Use the Keyboard

- **✨ Fix / 💼 Pro / ✂️ Shorter / 🤝 Friendly**:
  - Select text in any app (or leave cursor in the field to process the current paragraph).
  - Tap any mode button on the AI toolbar.
  - The AI will generate a suggestion preview.
  - Tap **✓ Accept** to replace the text in 1 click!
- **✍️ Ask (Custom Prompt)**:
  - Tap **✍️ Ask** to reveal the inline prompt field.
  - Type any prompt (e.g. *"translate to Spanish"*, *"make it sound excited"*, or *"write a polite decline"*) and tap **Ask ↵**.
- **Switch Engine on the Fly**:
  - Tap the badge (**⚡ Agnes** or **🧠 MiniMax**) on the top-left of the keyboard to instantly toggle between providers without leaving your current app.
- **🌐 1-Tap Keyboard Switcher**:
  - Tap the globe key (🌐) on the bottom row to quickly switch back to Gboard or Samsung Keyboard anytime you want.

---

## 🔒 Privacy & Local Storage
- API keys are stored strictly in local Android private app storage (`SharedPreferences`).
- No keystrokes are logged or sent to any third-party server other than the direct API calls made when you explicitly press an AI action button.

