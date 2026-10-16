# Product Requirement Document (PRD)
## Smart Question Paper Generator

---

### 1. Executive Summary
**Smart Question Paper Generator** is an AI-powered Android application built with Kotlin and Jetpack Compose. It empowers educators, teachers, academic institutions, and students to rapidly transform source study materials (book chapters, lecture summaries, or unit notes) into professionally formatted exam papers complete with instructions, question sections, and answer keys.

---

### 2. Product Vision & Target Audience

#### 2.1 Vision
To eliminate the manual labor of exam creation by leveraging Google Gemini AI models to generate high-quality, pedagogically balanced, multi-type question papers with customizable difficulty and bilingual support (English & Urdu).

#### 2.2 Target Audience
- **Teachers & Educators**: Primary, secondary, and higher education instructors needing quick unit tests or mid-term exams.
- **Tutors & Academy Owners**: Professionals needing customizable drill tests and practice papers.
- **Students & Self-Learners**: Individuals preparing for competitive exams who want active recall practice tests based on their textbook chapters.

---

### 3. Core Features & Functional Requirements

#### 3.1 Source Material Input
- **Text Material Entry**: Text box to paste chapter content, lecture notes, or summaries.
- **File Upload**: Native file picker allowing selection of `.txt`, `.pdf`, `.docx`, or document files.
- **Sample Material**: One-click action to load a pre-populated science chapter ("Photosynthesis & Cellular Respiration") for quick testing.

#### 3.2 Exam Configuration Options
- **Multi-Select Question Types**:
  - Multiple Choice Questions (MCQs)
  - Fill in the Blanks
  - True / False
  - Short Answer Questions
  - Long / Essay Questions
  - Match the Columns
- **Granular Controls Per Type**:
  - Checkbox toggle to enable/disable each question type.
  - Number of questions per type (customizable input).
  - Marks allocated per question (computes total section and overall paper marks automatically).
- **Difficulty Levels**:
  - Easy (recall & basic definitions)
  - Medium (conceptual understanding & application)
  - Hard (critical thinking & analytical reasoning)
  - Mixed (~30% Easy, ~50% Medium, ~20% Hard)
- **Language Switcher**: Toggle between English and Urdu (اردو).
- **Word Bank Option**: Optional toggle to attach a candidate word list for Fill in the Blanks questions.
- **Exam Header Metadata**: Customizable Institution Name, Subject/Chapter Title, and Time Allowed.
- **API Key Configuration**: Injected securely via AI Studio Secrets panel, with an optional custom key override setting.

#### 3.3 AI Generation Logic & Prompt Engineering
- **Model Integration**: Calls Gemini models via REST API (`v1beta/models/gemini-3.5-flash:generateContent`).
- **Structured JSON Schema**: Enforces strict JSON output containing:
  - Header metadata & general instructions.
  - Array of exam sections with section-specific instructions and question items.
  - MCQs formatted with 4 distinct options (`A)`, `B)`, `C)`, `D)`).
  - Column matching items (`columnA`, `columnB`).
  - Answer Key section with itemized correct answers and detailed explanations.

#### 3.4 Output & Examination Paper Formatting
- **Clean Paper Rendering**:
  - Styled header block with institutional title, subject, time allowed, and total marks.
  - Clearly demarcated sections (Section A, Section B, etc.).
  - Inline question marks display.
  - Option grids for MCQs and structured matching tables for Match the Columns.
  - Space for candidate answers on short/long questions.
- **Collapsible Answer Key**: Dedicated section at the end of the paper, collapsed by default to prevent spoilers.
- **Output Actions**:
  - **Download as PDF**: Generates a multi-page, formatted A4 PDF using Android's native `PdfDocument` engine and launches a system share intent.
  - **Copy to Clipboard**: Copies the entire question paper and answer key formatted as plain text.
  - **Regenerate**: Instantly generates a fresh set of questions from the same source material.

#### 3.5 Local Storage & History
- **Automatic Saving**: Every generated paper is serialized to a local SQLite database using **Room Database**.
- **Saved Papers Library**: View, review, re-export as PDF, or delete past generated papers offline.

---

### 4. Technical Architecture & Stack

| Component | Technology / Library |
| :--- | :--- |
| **Language** | Kotlin |
| **UI Framework** | Jetpack Compose (Material Design 3) |
| **Architecture** | MVVM (Model-View-ViewModel) + StateFlow |
| **Database** | Room Persistence Library |
| **Networking** | Retrofit 2 + OkHttp 3 |
| **JSON Parser** | Moshi + Kotlin Reflection Adapter |
| **PDF Engine** | Android Native `android.graphics.pdf.PdfDocument` |
| **AI Integration** | Google Gemini REST API (Gemini 3.5 Flash) |

---

### 5. UI & UX Guidelines

- **Theme Palette**:
  - **Primary**: Academic Blue (`#1E3A8A`) for trust, professionalism, and academic tone.
  - **Accent**: Amber Gold (`#D97706`) for total marks badges and answer key callouts.
  - **Background**: Light slate canvas (`#F8FAFC`) with crisp white exam cards.
- **Navigation**: Bottom Navigation bar with 3 main tabs:
  1. **Generate**: Source material entry & configuration screen.
  2. **Exam Paper**: Rendered paper view with PDF/Copy/Regenerate actions.
  3. **Saved Papers**: Offline paper library.
- **Loading State**: Non-blocking modal overlay with progress indicator and contextual generation status updates.

---

### 6. Non-Functional Requirements

1. **Performance**: Initial paper generation within 5–10 seconds.
2. **Reliability**: Graceful fallback and user alerts if the Gemini API key is missing or network connectivity fails.
3. **Offline Access**: Full access to previously generated papers and PDF creation without internet connectivity.
4. **Accessibility**: Touch targets compliant with 48dp M3 standard and high-contrast typography.
