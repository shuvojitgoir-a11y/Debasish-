package com.example.data

import androidx.compose.ui.graphics.Color

data class GlobalUserContext(
    val country: String = "Global / International",
    val preferredLanguage: String = "English",
    val knowledgeLevel: String = "Beginner",
    val ageGroup: String = "Adult / Professional",
    val learningGoal: String = "Learn practical skills & grow independently",
    val memoryEnabled: Boolean = true
)

data class AcademyDomain(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val accentColor: Color,
    val topics: List<String>,
    val policyNote: String? = null
)

data class SkillDepartment(
    val number: Int,
    val id: String,
    val title: String,
    val focusSummary: String,
    val starterProject: String,
    val safetyFocus: String
)

data class CountryDocumentCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val verificationTip: String
)

data class SmartTaskItem(
    val id: Long,
    val title: String,
    val category: String,
    val timeLabel: String,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

object DgAiGlobalCatalog {

    val SUPPORTED_COUNTRIES = listOf(
        "Global / International",
        "United States",
        "United Kingdom",
        "India",
        "Canada",
        "Australia",
        "Germany",
        "Japan",
        "United Arab Emirates",
        "Singapore",
        "Brazil",
        "France"
    )

    val SUPPORTED_LANGUAGES = listOf(
        "English",
        "Hindi",
        "Spanish",
        "French",
        "German",
        "Japanese",
        "Arabic",
        "Portuguese",
        "Bengali",
        "Korean",
        "Mandarin Chinese"
    )

    val KNOWLEDGE_LEVELS = listOf("Beginner", "Intermediate", "Advanced")

    val AGE_GROUPS = listOf(
        "Child (6-12)",
        "Student (13-18)",
        "Young Adult (19-25)",
        "Adult / Professional"
    )

    val ACADEMIES: List<AcademyDomain> = listOf(
        AcademyDomain(
            id = "universal_learning",
            title = "Universal Learning & Future Education",
            subtitle = "AI, Science, Math, Space, Computer Education & Quizzes",
            badge = "STEM & AI",
            accentColor = Color(0xFF00F0FF),
            topics = listOf(
                "Artificial Intelligence & Future Tech",
                "Physics & Everyday Mechanics",
                "Chemistry & Material Science",
                "Biology & Human Health Basics",
                "Practical Mathematics & Logic",
                "Space, Astronomy & Satellites",
                "Computer Fundamentals & Digital Literacy"
            )
        ),
        AcademyDomain(
            id = "universal_language",
            title = "Universal Language Academy",
            subtitle = "Speaking, Reading, Writing, Grammar, Pronunciation & Practice",
            badge = "LANGUAGES",
            accentColor = Color(0xFF387BFF),
            topics = listOf(
                "Everyday Practical Conversations",
                "Pronunciation & Listening Practice",
                "Core Vocabulary & Flash Phrases",
                "Essential Grammar Without Confusion",
                "Reading & Writing Confidence",
                "Workplace, Travel & Study Communication"
            ),
            policyNote = "Aarti responds strictly in your selected language without unnecessary language mixing."
        ),
        AcademyDomain(
            id = "youtube_social_academy",
            title = "YouTube & Social Media Academy",
            subtitle = "A-to-Z Niche, Fresh Hooks, Storytelling, SEO, Thumbnails & Growth",
            badge = "CREATOR A-Z",
            accentColor = Color(0xFFFF2A85),
            topics = listOf(
                "Channel Setup & Niche Research",
                "Fresh Non-Repetitive Video Hooks",
                "Storytelling & Retention Scripting",
                "Titles, Descriptions, Tags & Thumbnails",
                "Publishing Calendar & Analytics Review",
                "Monetization Readiness & Community Care"
            ),
            policyNote = "Every script uses a fresh, topic-specific opening hook rather than repeating the same intro lines."
        ),
        AcademyDomain(
            id = "digital_business",
            title = "Social Media & Digital Business",
            subtitle = "Freelancing, E-Commerce, Branding, Sales, Pricing & Clients",
            badge = "BUSINESS",
            accentColor = Color(0xFFA855F7),
            topics = listOf(
                "Content Creator Business Setup",
                "Freelancing & Service Packaging",
                "Digital Marketing & Client Outreach",
                "E-Commerce & Online Store Operations",
                "Pricing, Budgeting & Customer Management",
                "Live Q&A & Client Pitch Practice"
            )
        ),
        AcademyDomain(
            id = "life_financial_freedom",
            title = "Life Skills & Financial Freedom",
            subtitle = "Earning Skills, Saving, Budgeting, Basic Investing & Low-Budget Ideas",
            badge = "FINANCE",
            accentColor = Color(0xFF00E676),
            topics = listOf(
                "Beginner Budgeting & Saving Habits",
                "Practical Earning & Skill Monetization",
                "Low-Budget Small Business Planning",
                "Basic Investing & Risk Literacy",
                "Entrepreneurship & Cashflow Control",
                "Long-Term Financial Stability"
            ),
            policyNote = "Realistic step-by-step financial education only. DG AI never guarantees income, wealth, or returns."
        ),
        AcademyDomain(
            id = "personal_growth",
            title = "Personal Growth & Human Development",
            subtitle = "Self-Discipline, Kindness, Routines, Decision-Making & Confidence",
            badge = "CHARACTER",
            accentColor = Color(0xFFF472B6),
            topics = listOf(
                "Self-Discipline & Daily Routines",
                "Time Management & Consistency",
                "Kindness, Respect & Healthy Relationships",
                "Emotional Awareness & Self-Control",
                "Decision-Making & Learning from Failure",
                "Confidence, Communication & Lifelong Learning"
            )
        ),
        AcademyDomain(
            id = "coding_programming",
            title = "Coding & Programming Academy",
            subtitle = "Java, Kotlin, HTML/CSS/JS, Backend, APIs, Databases & Cybersecurity",
            badge = "CODING",
            accentColor = Color(0xFFFFD600),
            topics = listOf(
                "Programming Logic & Fundamentals",
                "Java & Kotlin Object-Oriented Design",
                "HTML, CSS & Responsive JavaScript",
                "Backend APIs & Database Modeling",
                "Android App Architecture & Testing",
                "Cybersecurity & Secure Coding Basics"
            )
        )
    )

    val SKILL_DEPARTMENTS: List<SkillDepartment> = listOf(
        SkillDepartment(1, "electronics", "Electronics", "Circuits, soldering, multimeter diagnostics & components", "Build a safe USB voltage & continuity tester", "Disconnect mains power and verify polarity before testing."),
        SkillDepartment(2, "science", "Science", "Practical physics, chemistry & biology experiments", "Home water filtration & pH observation lab", "Wear eye protection and avoid mixing reactive chemicals."),
        SkillDepartment(3, "ai_tech", "AI & Technology", "Prompt engineering, automation workflows & AI safety", "Design a personal study & productivity assistant", "Never share passwords or sensitive IDs in public prompts."),
        SkillDepartment(4, "mobile_digital", "Mobile & Digital Skills", "Smartphone security, backups, storage & productivity", "Audit app permissions and set encrypted backups", "Only install apps from official verified app stores."),
        SkillDepartment(5, "app_web_building", "App & Website Building", "UI/UX wireframes, responsive web & Android apps", "Ship a clean portfolio website & mobile checklist app", "Validate inputs and never hardcode private API keys."),
        SkillDepartment(6, "business_finance", "Business & Finance", "Bookkeeping, pricing, invoicing & customer trust", "Create a monthly budget & unit-cost ledger", "Keep realistic assumptions; avoid unverified financial schemes."),
        SkillDepartment(7, "engineering_mfg", "Engineering & Manufacturing", "CAD fundamentals, tolerances, materials & QA", "Measure & draft a modular bracket with tolerances", "Follow machine guards and personal protective equipment rules."),
        SkillDepartment(8, "repairing_practical", "Repairing & Practical Skills", "Tool handling, fault isolation & appliance care", "Diagnose loose cords, hinges & mechanical wear", "Unplug devices completely and discharge capacitors safely."),
        SkillDepartment(9, "creative_professional", "Creative & Professional Skills", "Design, copywriting, presentations & portfolio craft", "Produce a crisp pitch deck and visual brand kit", "Use licensed or original assets only."),
        SkillDepartment(10, "medical_first_aid", "Medical, Healthcare & First Aid", "Basic first-aid response, hygiene & emergency readiness", "Assemble a family first-aid checklist & emergency card", "Educational guidance only—call local emergency services for medical care."),
        SkillDepartment(11, "agriculture_animal", "Agriculture, Farming & Animal Care", "Soil health, irrigation, composting & livestock care", "Start a seasonal compost & moisture schedule", "Follow safe handling for tools and agricultural inputs."),
        SkillDepartment(12, "construction_civil", "Construction, Architecture & Civil Engineering", "Blueprint reading, load basics, materials & site safety", "Measure room layout & estimate tile/paint quantities", "Structural work requires licensed engineers and local permits."),
        SkillDepartment(13, "electrical_plumbing", "Electrical, Plumbing & Home Maintenance", "Breaker awareness, faucet seals, leaks & home upkeep", "Replace a dripping tap washer & check GFCI outlets", "Shut off main breaker/water valve before any maintenance."),
        SkillDepartment(14, "automotive_vehicle", "Transport, Automotive & Vehicle Maintenance", "Tire pressure, fluids, battery checks & road safety", "Perform a 10-point pre-trip vehicle inspection", "Use wheel chocks and jack stands—never work under an unsupported vehicle."),
        SkillDepartment(15, "food_cooking_hospitality", "Food, Cooking, Nutrition & Hospitality", "Balanced nutrition, food hygiene, prep & guest care", "Plan a balanced weekly meal & prep checklist", "Keep raw and cooked foods separate; cook to safe temperatures."),
        SkillDepartment(16, "fashion_beauty_care", "Fashion, Beauty & Personal Care", "Garment stitching, fabric care, grooming & skin safety", "Mend seams and build a fabric-care guide", "Patch-test products and sanitize grooming tools."),
        SkillDepartment(17, "art_music_media", "Art, Music, Photography & Media", "Composition, lighting, sound design & visual storytelling", "Shoot a 3-shot story sequence with natural lighting", "Back up raw media and respect copyright/privacy in public."),
        SkillDepartment(18, "communication_languages", "Communication, Languages & Personal Development", "Active listening, public speaking & clear writing", "Prepare a clear 2-minute structured introduction", "Communicate respectfully and adapt tone to your audience."),
        SkillDepartment(19, "environment_sustainability", "Environment, Climate, Energy & Sustainability", "Solar basics, energy saving, recycling & water care", "Run a home electricity & water waste reduction audit", "Follow local recycling rules for batteries and e-waste."),
        SkillDepartment(20, "law_civic_literacy", "Law, Public Services & Civic Literacy", "Citizen rights, contracts awareness, privacy & public portals", "Verify official government portal domains before applying", "General civic education only—consult licensed legal counsel for legal advice.")
    )

    val DOCUMENT_CATEGORIES: List<CountryDocumentCategory> = listOf(
        CountryDocumentCategory("passport", "Passport & Travel Docs", "First-time application, renewal, supporting IDs & status tracking", "Verify official foreign-ministry / immigration portal domains."),
        CountryDocumentCategory("national_id", "National Identity Card", "Citizen/resident ID registration, updates, biometric appointment & replacements", "Check your country's official civil registry before submitting forms."),
        CountryDocumentCategory("birth_death", "Birth & Death Certificates", "Vital records registration, certified copies, corrections & apostille info", "Issued exclusively by authorized municipal or vital statistics offices."),
        CountryDocumentCategory("tax_id", "Tax Registration & Filing Docs", "Taxpayer ID, annual returns, deductions & official receipts", "Only enter sensitive tax IDs on official encrypted government tax portals."),
        CountryDocumentCategory("driving_licence", "Driving Licence & Vehicle Permits", "Learner permits, road tests, renewals & international driving permits", "Use official transport department booking portals; avoid third-party touts."),
        CountryDocumentCategory("bank_kyc", "Bank Account & KYC Verification", "Address proof, identity verification, account opening & fraud checks", "Never share OTPs, PINs, or full card numbers with anyone."),
        CountryDocumentCategory("education_certs", "Education Certificates & Transcripts", "Equivalency, attestation, duplicate transcripts & scholarship docs", "Request certified copies directly from your school, board, or university."),
        CountryDocumentCategory("property_records", "Property, Land & Rental Docs", "Title deeds, tenancy agreements, tax receipts & registration checks", "Always cross-check official land registry records and licensed notaries."),
        CountryDocumentCategory("business_reg", "Business Registration & Permits", "Sole proprietorship, LLC/company registration, trade licence & tax ID", "Confirm filing fees and rules directly on your jurisdiction's business registry."),
        CountryDocumentCategory("residence_proof", "Residence & Address Proofs", "Utility bills, municipal registration, visa address updates & renewals", "Keep digital backups safely stored with user-controlled encryption.")
    )
}
