package com.example.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

enum class CompletionKind(val badge: String) {
    EMMET("EMMET"),
    SNIPPET("SNIP"),
    VARIABLE("VAR"),
    FUNCTION("FN"),
    KEYWORD("KW"),
    TAG("TAG"),
    PROPERTY("PROP"),
    CLASS("CLS"),
}

data class CompletionItem(
    val label: String,
    val detail: String,
    val kind: CompletionKind,
    val insertText: String,
    val cursorOffsetInInsert: Int = insertText.length,
    val replaceLength: Int,
)

object CodeIntelligenceEngine {

    private val PHP_FUNCTIONS = listOf(
        // Core output & inspection
        "echo" to "طباعة نص إلى المخرجات",
        "print " to "طباعة قيمة نصية",
        "printf(" to "طباعة نص منسق",
        "sprintf(" to "تنسيق نص وإرجاعه",
        "var_dump(" to "عرض تفاصيل المتغير والنوع",
        "print_r(" to "طباعة مصفوفة بصورة مقروءة",
        "var_export(" to "تصدير تمثيل PHP للمتغير",
        "die(" to "إيقاف التنفيذ مع رسالة",
        "exit(" to "إنهاء السكريبت",
        // Type & variable checks
        "isset(" to "فحص وجود متغير أو مفتاح",
        "empty(" to "فحص إن كان المتغير فارغاً",
        "unset(" to "حذف متغير أو مفتاح مصفوفة",
        "is_array(" to "فحص هل القيمة مصفوفة",
        "is_string(" to "فحص هل القيمة نصية",
        "is_numeric(" to "فحص هل القيمة رقمية",
        "is_int(" to "فحص هل القيمة عدد صحيح",
        "is_bool(" to "فحص هل القيمة منطقية",
        "is_null(" to "فحص هل القيمة null",
        "gettype(" to "الحصول على نوع المتغير",
        "intval(" to "تحويل إلى عدد صحيح",
        "floatval(" to "تحويل إلى عدد عشري",
        "strval(" to "تحويل إلى نص",
        "define(" to "تعريف ثابت عام",
        "defined(" to "فحص تعريف ثابت",
        // String library
        "strlen(" to "طول النص بالبايت",
        "mb_strlen(" to "طول النص متعدد البايت (عربي UTF-8)",
        "mb_substr(" to "قص نص متعدد البايت بأمان",
        "substr(" to "استخراج جزء من النص",
        "trim(" to "إزالة الفراغات من الطرفين",
        "ltrim(" to "إزالة الفراغات من البداية",
        "rtrim(" to "إزالة الفراغات من النهاية",
        "strtolower(" to "تحويل لحروف صغيرة",
        "strtoupper(" to "تحويل لحروف كبيرة",
        "ucfirst(" to "تكبير أول حرف",
        "str_replace(" to "استبدال جزء من النص",
        "str_ireplace(" to "استبدال نص غير حساس لحالة الأحرف",
        "str_contains(" to "التحقق من احتواء النص",
        "str_starts_with(" to "التحقق من بداية النص",
        "str_ends_with(" to "التحقق من نهاية النص",
        "strpos(" to "موقع أول ظهور لنص فرعي",
        "explode(" to "تقسيم نص إلى مصفوفة",
        "implode(" to "دمج مصفوفة إلى نص",
        "str_repeat(" to "تكرار نص عدة مرات",
        "str_pad(" to "إكمال النص لطول محدد",
        "number_format(" to "تنسيق الأرقام بالفواصل",
        "nl2br(" to "تحويل الأسطر الجديدة إلى <br>",
        "strip_tags(" to "إزالة وسوم HTML من النص",
        "htmlspecialchars(" to "تشفير رموز HTML للحماية من XSS",
        "htmlentities(" to "تحويل كل الرموز الخاصة إلى كيانات HTML",
        "urlencode(" to "ترميز نص للروابط URL",
        "urldecode(" to "فك ترميز نص رابط URL",
        "parse_url(" to "تحليل مكونات رابط URL",
        "http_build_query(" to "بناء معاملات استعلام URL",
        // Regex
        "preg_match(" to "مطابقة تعبير نمطي Regex",
        "preg_match_all(" to "مطابقة جميع نتائج Regex",
        "preg_replace(" to "استبدال باستخدام تعبير نمطي",
        "preg_split(" to "تقسيم نص عبر Regex",
        // Arrays library
        "count(" to "حساب عدد عناصر المصفوفة",
        "array_push(" to "إضافة عنصر لنهاية المصفوفة",
        "array_pop(" to "حذف وإرجاع آخر عنصر",
        "array_shift(" to "حذف وإرجاع أول عنصر",
        "array_unshift(" to "إضافة عنصر لبداية المصفوفة",
        "array_map(" to "تطبيق دالة على كل عنصر",
        "array_filter(" to "تصفية عناصر المصفوفة",
        "array_reduce(" to "اختزال المصفوفة لقيمة واحدة",
        "array_merge(" to "دمج مصفوفتين أو أكثر",
        "array_keys(" to "جلب جميع مفاتيح المصفوفة",
        "array_values(" to "جلب جميع قيم المصفوفة",
        "array_key_exists(" to "فحص وجود مفتاح بالمصفوفة",
        "in_array(" to "التحقق من وجود قيمة داخل مصفوفة",
        "array_search(" to "البحث عن مفتاح قيمة",
        "array_unique(" to "إزالة القيم المكررة",
        "array_slice(" to "استقطاع جزء من مصفوفة",
        "array_splice(" to "تعديل أو حذف جزء من مصفوفة",
        "array_reverse(" to "عكس ترتيب المصفوفة",
        "array_column(" to "استخراج عمود من مصفوفة سجلات",
        "array_chunk(" to "تقسيم مصفوفة لمجموعات",
        "array_sum(" to "مجموع عناصر المصفوفة",
        "sort(" to "ترتيب تصاعدي للمصفوفة",
        "rsort(" to "ترتيب تنازلي للمصفوفة",
        "usort(" to "ترتيب مخصص بدالة مقارنة",
        "ksort(" to "ترتيب حسب المفاتيح",
        "range(" to "إنشاء مصفوفة نطاق أرقام",
        // Math
        "abs(" to "القيمة المطلقة",
        "round(" to "تقريب رقم عشري",
        "ceil(" to "تقريب للأعلى",
        "floor(" to "تقريب للأسفل",
        "min(" to "أصغر قيمة",
        "max(" to "أكبر قيمة",
        "random_int(" to "رقم عشوائي آمن تشفيرياً",
        "random_bytes(" to "بايتات عشوائية آمنة",
        "bin2hex(" to "تحويل بايتات إلى نص سادس عشري",
        // JSON & Crypto & Security
        "json_encode(" to "تحويل مصفوفة إلى نص JSON",
        "json_decode(" to "تحويل نص JSON إلى مصفوفة PHP",
        "JSON_UNESCAPED_UNICODE" to "إبقاء الحروف العربية بدون ترميز \\u",
        "JSON_PRETTY_PRINT" to "تنسيق JSON مقروء بمسافات",
        "password_hash(" to "تشفير كلمة مرور بأمان",
        "password_verify(" to "التحقق من كلمة المرور",
        "PASSWORD_DEFAULT" to "خوارزمية التشفير الافتراضية",
        "hash('sha256', " to "حساب تجزئة SHA-256",
        "hash_equals(" to "مقارنة آمنة للتوكنات ضد هجمات التوقيت",
        "base64_encode(" to "ترميز Base64",
        "base64_decode(" to "فك ترميز Base64",
        "filter_var(" to "فلترة وتحقق من البريد والروابط",
        "FILTER_VALIDATE_EMAIL" to "التحقق من صحة البريد الإلكتروني",
        "csrf_token" to "توليد رمز حماية CSRF عبر random_bytes",
        // HTTP, Sessions & Headers
        "header(" to "إرسال ترويسة HTTP",
        "http_response_code(" to "تعيين رمز حالة HTTP",
        "session_start()" to "بدء الجلسة",
        "session_destroy()" to "إنهاء الجلسة بالكامل",
        "session_regenerate_id(true)" to "تجديد معرف الجلسة للأمان",
        "setcookie(" to "تعيين ملف تعريف ارتباط Cookie",
        "require_once " to "تضمين ملف PHP مرة واحدة",
        "include_once " to "إدراج ملف PHP اختيارياً",
        // Filesystem
        "file_get_contents(" to "قراءة محتوى ملف أو جسم الطلب",
        "file_put_contents(" to "كتابة نص إلى ملف",
        "file_exists(" to "فحص وجود ملف أو مجلد",
        "is_dir(" to "فحص هل المسار مجلد",
        "mkdir(" to "إنشاء مجلد جديد",
        "unlink(" to "حذف ملف",
        "scandir(" to "عرض محتويات مجلد",
        "basename(" to "استخراج اسم الملف من المسار",
        "dirname(" to "استخراج مسار المجلد الأب",
        "pathinfo(" to "معلومات الامتداد والاسم للملف",
        "move_uploaded_file(" to "نقل ملف مرفوع بأمان",
        "filesize(" to "حجم الملف بالبايت",
        // Date & Time
        "date('Y-m-d H:i:s')" to "التاريخ والوقت الحالي",
        "time()" to "الختم الزمني Unix الحالي",
        "strtotime(" to "تحويل نص تاريخ إلى ختم زمني",
        "DateTime" to "كائن التاريخ والوقت القياسي",
        // PDO & SQLite
        "new PDO('sqlite:' . __DIR__ . '/app.db')" to "اتصال PDO بقاعدة بيانات SQLite",
        "PDO::FETCH_ASSOC" to "جلب الصفوف كمصفوفة ترابطية",
        "PDO::ATTR_ERRMODE" to "نمط أخطاء PDO",
        "PDO::ERRMODE_EXCEPTION" to "رمي استثناء عند خطأ SQL",
        "prepare(" to "تجهيز استعلام PDO آمن",
        "execute([" to "تنفيذ الاستعلام المجهز",
        "fetchAll(PDO::FETCH_ASSOC)" to "جلب كل الصفوف",
        "fetch(PDO::FETCH_ASSOC)" to "جلب صف واحد",
        "fetchColumn()" to "جلب قيمة العمود الأول",
        "rowCount()" to "عدد الصفوف المتأثرة",
        "lastInsertId()" to "آخر معرف صف مضاف",
        "beginTransaction()" to "بدء معاملة قاعدة بيانات",
        "commit()" to "تأكيد المعاملة",
        "rollBack()" to "التراجع عن المعاملة",
        // Superglobals
        "\$_POST['" to "بيانات نموذج POST",
        "\$_GET['" to "معاملات رابط GET",
        "\$_REQUEST['" to "بيانات GET/POST المشتركة",
        "\$_SESSION['" to "متغيرات الجلسة",
        "\$_COOKIE['" to "ملفات الارتباط Cookies",
        "\$_FILES['" to "الملفات المرفوعة عبر النموذج",
        "\$_SERVER['REQUEST_METHOD']" to "طريقة الطلب HTTP",
        "\$_SERVER['REQUEST_URI']" to "مسار الطلب الحالي",
        "__DIR__" to "مسار المجلد الحالي للملف",
        "__FILE__" to "المسار الكامل للملف الحالي",
    )

    private val HTML_TAGS_AND_ATTRS = listOf(
        // Semantic & Structure
        "html" to "الجذر الرئيسي لصفحة HTML5",
        "head" to "ترويسة الميتا والروابط",
        "body" to "جسم الصفحة المرئي",
        "div" to "حاوية بلوك عامة",
        "span" to "عنصر نصي مضمّن",
        "section" to "قسم دلالي في الصفحة",
        "header" to "ترويسة الصفحة أو القسم",
        "footer" to "تذييل الصفحة",
        "main" to "المحتوى الرئيسي",
        "nav" to "شريط التنقل",
        "aside" to "شريط جانبي مكمل",
        "article" to "مقال أو بطاقة مستقلة",
        "figure" to "حاوية صورة أو رسم",
        "figcaption" to "وصف توضيحي للصورة",
        "details" to "عنصر قابل للطي والتوسيع",
        "summary" to "عنوان عنصر details",
        "dialog" to "نافذة حوار HTML5 أصلية",
        // Typography
        "h1" to "عنوان رئيسي مستوى 1",
        "h2" to "عنوان فرعي مستوى 2",
        "h3" to "عنوان فرعي مستوى 3",
        "p" to "فقرة نصية",
        "strong" to "نص عريض مهم",
        "em" to "نص مائل للتأكيد",
        "code" to "كود برمجي مضمن",
        "pre" to "نص منسق مسبقاً",
        "blockquote" to "اقتباس نصي",
        "br" to "فاصل سطر",
        "hr" to "خط فاصل أفقي",
        // Forms & Inputs
        "form" to "نموذج إدخال بيانات",
        "label" to "تسمية حقل إدخال",
        "input" to "حقل إدخال",
        "button" to "زر تفاعلي",
        "select" to "قائمة منسدلة",
        "option" to "خيار داخل قائمة منسدلة",
        "textarea" to "مربع نص متعدد الأسطر",
        "fieldset" to "تجميع حقول النموذج",
        "legend" to "عنوان مجموعة الحقول",
        "datalist" to "قائمة اقتراحات للحقل",
        "progress" to "شريط تقدم",
        // Tables & Lists
        "table" to "جدول بيانات",
        "thead" to "رأس الجدول",
        "tbody" to "جسم الجدول",
        "tr" to "صف في الجدول",
        "th" to "خلية عنوان عمود",
        "td" to "خلية بيانات",
        "ul" to "قائمة نقطية",
        "ol" to "قائمة مرقمة",
        "li" to "عنصر قائمة",
        // Links & Media
        "a" to "رابط تشعبي",
        "img" to "عنصر صورة",
        "picture" to "صور متجاوبة متعددة الدقة",
        "video" to "مشغل فيديو HTML5",
        "audio" to "مشغل صوت HTML5",
        "source" to "مصدر وسائط للفيديو/الصوت",
        "canvas" to "لوحة رسم 2D/WebGL",
        "svg" to "رسم متجهي SVG",
        "iframe" to "إطار تضمين صفحة",
        // Resources & Meta
        "meta" to "وسم بيانات وصفية SEO/Viewport",
        "title" to "عنوان الصفحة في المتصفح",
        "script" to "كود أو ملف JavaScript",
        "style" to "أنماط CSS مضمنة",
        "link" to "ربط ورقة أنماط خارجية",
        // Common Attributes & ARIA
        "class=\"" to "تحديد أصناف CSS",
        "id=\"" to "معرّف فريد للعنصر",
        "style=\"" to "تنسيق CSS مباشر",
        "href=\"" to "وجهة الرابط",
        "src=\"" to "مسار الملف أو الصورة",
        "alt=\"" to "نص بديل للصورة",
        "type=\"" to "نوع الحقل أو الزر",
        "name=\"" to "اسم الحقل عند الإرسال",
        "value=\"" to "القيمة الافتراضية للحقل",
        "placeholder=\"" to "نص إرشادي داخل الحقل",
        "method=\"POST\"" to "إرسال النموذج عبر POST",
        "action=\"" to "رابط معالجة النموذج",
        "enctype=\"multipart/form-data\"" to "دعم رفع الملفات في النموذج",
        "required" to "حقل إجباري",
        "aria-label=\"" to "وصف قارئ الشاشة Accessibility",
        "data-" to "خاصية بيانات مخصصة dataset",
    )

    private val CSS_PROPERTIES = listOf(
        // Layout: Display, Flex, Grid
        "display: " to "نوع عرض العنصر (flex, grid, block)",
        "flex-direction: " to "اتجاه عناصر Flex",
        "flex-wrap: wrap;" to "التفاف عناصر Flex",
        "flex: 1;" to "تمدد عنصر Flex",
        "justify-content: " to "المحاذاة الأفقية",
        "align-items: " to "المحاذاة العمودية",
        "place-items: center;" to "توسيط Grid عمودياً وأفقياً",
        "grid-template-columns: " to "أعمدة الشبكة CSS Grid",
        "grid-template-rows: " to "صفوف الشبكة CSS Grid",
        "gap: " to "المسافة بين العناصر",
        "position: " to "موضع العنصر (relative, absolute, fixed, sticky)",
        "inset: 0;" to "تمديد العنصر على كامل الحاوية",
        "top: " to "الإزاحة من الأعلى",
        "right: " to "الإزاحة من اليمين",
        "bottom: " to "الإزاحة من الأسفل",
        "left: " to "الإزاحة من اليسار",
        "z-index: " to "ترتيب الطبقة العمودية",
        "overflow: hidden;" to "إخفاء المحتوى الزائد",
        "overflow-y: auto;" to "تمرير عمودي تلقائي",
        // Sizing & Spacing
        "width: " to "العرض",
        "min-width: " to "الحد الأدنى للعرض",
        "max-width: " to "الحد الأقصى للعرض",
        "height: " to "الارتفاع",
        "min-height: 100vh;" to "ارتفاع لا يقل عن الشاشة",
        "padding: " to "الحشوة الداخلية",
        "margin: " to "الهامش الخارجي",
        "box-sizing: border-box;" to "حساب الأبعاد شامل الإطار",
        "aspect-ratio: " to "نسبة العرض للارتفاع",
        // Colors, Glass, Borders & Shadows
        "background: " to "خلفية العنصر أو التدرج",
        "background-color: " to "لون الخلفية",
        "background-image: linear-gradient(" to "تدرج لوني خطي",
        "background-size: cover;" to "تغطية الخلفية بالكامل",
        "color: " to "لون النص",
        "opacity: " to "الشفافية 0..1",
        "border: " to "الإطار الخارجي",
        "border-radius: " to "استدارة الزوايا",
        "outline: " to "حد التركيز الخارجي",
        "box-shadow: " to "ظل العنصر",
        "text-shadow: " to "ظل النص",
        "backdrop-filter: blur(16px) saturate(160%);" to "تأثير الزجاج السائل المموّه",
        "filter: " to "مرشح بصري (blur, brightness)",
        // Typography
        "font-family: " to "نوع الخط",
        "font-size: " to "حجم الخط",
        "font-weight: " to "سُمك الخط",
        "line-height: " to "ارتفاع السطر",
        "letter-spacing: " to "التباعد بين الأحرف",
        "text-align: " to "محاذاة النص",
        "text-decoration: none;" to "إزالة خط الرابط",
        "white-space: nowrap;" to "منع التفاف النص",
        "text-overflow: ellipsis;" to "اختصار النص الطويل بـ ...",
        // Interaction & Motion
        "cursor: pointer;" to "مؤشر اليد عند التمرير",
        "user-select: none;" to "منع تحديد النص",
        "pointer-events: none;" to "تجاهل نقرات المؤشر",
        "transition: all 0.25s ease;" to "حركة انتقال سلسة",
        "transform: " to "تحويل وتكبير وتحريك العنصر",
        "animation: " to "تشغيل حركة @keyframes",
        "@media (max-width: 768px) {\n    \n}" to "استعلام شاشة الجوال",
        "@keyframes " to "تعريف إطارات حركة CSS",
        ":root {\n    --\n}" to "تعريف متغيرات CSS العامة",
        "var(--" to "استخدام متغير CSS مخصص",
        "clamp(" to "قيمة متجاوبة بين حد أدنى وأقصى",
    )

    private val JS_SYMBOLS = listOf(
        // DOM & Events
        "document.querySelector('" to "اختيار أول عنصر مطابق",
        "document.querySelectorAll('" to "اختيار كل العناصر المطابقة",
        "document.getElementById('" to "اختيار عنصر بالمعرّف",
        "document.createElement('" to "إنشاء عنصر HTML جديد",
        "addEventListener('" to "إضافة مستمع حدث",
        "removeEventListener('" to "إزالة مستمع حدث",
        "DOMContentLoaded" to "حدث اكتمال تحميل DOM",
        "preventDefault()" to "منع السلوك الافتراضي للحدث",
        "stopPropagation()" to "إيقاف انتشار الحدث",
        "classList.toggle('" to "تبديل صنف CSS",
        "classList.add('" to "إضافة صنف CSS",
        "classList.remove('" to "حذف صنف CSS",
        "classList.contains('" to "فحص وجود صنف CSS",
        "innerHTML = " to "تعديل محتوى HTML الداخلي",
        "textContent = " to "تعديل النص الآمن داخل العنصر",
        "appendChild(" to "إلحاق عنصر فرعي",
        "setAttribute('" to "تعيين خاصية للعنصر",
        "getAttribute('" to "قراءة خاصية من العنصر",
        "dataset." to "قراءة خصائص data-*",
        // Network & Async
        "fetch('" to "إرسال طلب HTTP غير متزامن",
        "async function " to "دالة غير متزامنة",
        "await " to "انتظار Promise",
        "Promise.all([" to "انتظار عدة وعود معاً",
        "new FormData(" to "تجهيز بيانات نموذج وملفات للرفع",
        "new URLSearchParams(" to "بناء وقراءة معاملات الرابط",
        "AbortController" to "إلغاء طلبات Fetch الجارية",
        // Core ES6+ & Data
        "const " to "تعريف ثابت ES6",
        "let " to "تعريف متغير قابل للتعديل",
        "console.log(" to "طباعة في وحدة التحكم",
        "console.error(" to "طباعة خطأ في وحدة التحكم",
        "console.table(" to "عرض مصفوفة كجدول في Console",
        "JSON.stringify(" to "تحويل كائن إلى JSON",
        "JSON.parse(" to "تحويل JSON إلى كائن",
        "Object.keys(" to "جلب مفاتيح الكائن",
        "Object.values(" to "جلب قيم الكائن",
        "Object.entries(" to "جلب أزواج مفتاح-قيمة",
        "Array.from(" to "تحويل قائمة إلى مصفوفة حقيقية",
        ".map((" to "تحويل عناصر المصفوفة",
        ".filter((" to "تصفية عناصر المصفوفة",
        ".reduce((" to "اختزال عناصر المصفوفة",
        ".find((" to "البحث عن أول عنصر مطابق",
        ".forEach((" to "التكرار على كل عنصر",
        ".includes(" to "التحقق من احتواء قيمة",
        // Storage, Timers & Web APIs
        "localStorage.getItem('" to "قراءة من التخزين المحلي",
        "localStorage.setItem('" to "حفظ في التخزين المحلي",
        "localStorage.removeItem('" to "حذف مفتاح من التخزين المحلي",
        "sessionStorage.getItem('" to "قراءة من تخزين الجلسة",
        "navigator.clipboard.writeText(" to "نسخ نص إلى الحافظة",
        "setTimeout(() => {\n    \n}, 300);" to "مؤقت تأخير",
        "setInterval(() => {\n    \n}, 1000);" to "مؤقت متكرر",
        "requestAnimationFrame(" to "مزامنة حركة 60fps مع الشاشة",
        "new Intl.DateTimeFormat('ar'" to "تنسيق التاريخ بالعربية",
        "try {\n    \n} catch (err) {\n    console.error(err);\n}" to "التقاط الأخطاء",
    )

    private val SQL_SYMBOLS = listOf(
        "SELECT " to "استعلام قراءة",
        "SELECT * FROM " to "قراءة جميع الأعمدة من جدول",
        "DISTINCT " to "إزالة التكرار من النتائج",
        "INSERT INTO " to "إدراج صف جديد",
        "VALUES (" to "قيم الإدراج",
        "UPDATE " to "تحديث بيانات جدول",
        "SET " to "تحديد الأعمدة المحدثة",
        "DELETE FROM " to "حذف صفوف",
        "CREATE TABLE IF NOT EXISTS " to "إنشاء جدول جديد بأمان",
        "ALTER TABLE " to "تعديل هيكل جدول",
        "DROP TABLE IF EXISTS " to "حذف جدول",
        "CREATE INDEX IF NOT EXISTS " to "إنشاء فهرس لتسريع الاستعلام",
        "PRIMARY KEY AUTOINCREMENT" to "مفتاح رئيسي متزايد تلقائياً",
        "FOREIGN KEY (" to "مفتاح أجنبي للربط بين الجداول",
        "REFERENCES " to "الجدول المرجعي للمفتاح الأجنبي",
        "NOT NULL" to "منع القيم الفارغة",
        "UNIQUE" to "ضمان عدم تكرار القيمة",
        "DEFAULT CURRENT_TIMESTAMP" to "تاريخ ووقت الإنشاء تلقائياً",
        "WHERE " to "شرط التصفية",
        "AND " to "ربط شرطين معاً",
        "OR " to "أحد الشرطين",
        "LIKE '%" to "بحث نصي جزئي",
        "IN (" to "مطابقة ضمن قائمة قيم",
        "BETWEEN " to "نطاق بين قيمتين",
        "ORDER BY " to "ترتيب النتائج",
        "GROUP BY " to "تجميع الصفوف",
        "HAVING " to "شرط على المجموعات",
        "LIMIT " to "تحديد عدد النتائج",
        "OFFSET " to "تجاوز عدد صفوف للترقيم",
        "INNER JOIN " to "ربط داخلي بين جدولين",
        "LEFT JOIN " to "ربط يساري يحتفظ بصفوف الجدول الأول",
        "COUNT(*)" to "حساب عدد الصفوف",
        "SUM(" to "مجموع قيم عمود",
        "AVG(" to "المتوسط الحسابي",
        "MIN(" to "أصغر قيمة في العمود",
        "MAX(" to "أكبر قيمة في العمود",
        "COALESCE(" to "قيمة بديلة عند null",
        "PRAGMA foreign_keys = ON;" to "تفعيل المفاتيح الأجنبية في SQLite",
        "PRAGMA table_info(" to "عرض أعمدة وبنية الجدول",
    )

    private val JSON_SYMBOLS = listOf(
        "\"name\": \"" to "اسم الحزمة أو المشروع",
        "\"version\": \"1.0.0\"" to "رقم الإصدار",
        "\"description\": \"" to "وصف المشروع",
        "\"status\": \"ok\"" to "حالة الاستجابة",
        "\"data\": []" to "مصفوفة البيانات",
        "\"error\": null" to "حقل الخطأ",
        "\"enabled\": true" to "تفعيل الخاصية",
        "\"items\": []" to "قائمة العناصر",
    )

    private val VOID_HTML_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr",
    )

    fun extractTokenBeforeCursor(text: String, cursorOffset: Int): String {
        val safe = cursorOffset.coerceIn(0, text.length)
        var start = safe
        while (start > 0) {
            val ch = text[start - 1]
            if (ch.isLetterOrDigit() || ch in setOf('_', '$', '-', '.', '#', '>', '+', '*', ':', '!', '{', '}')) {
                start--
            } else {
                break
            }
        }
        return text.substring(start, safe)
    }

    fun getCompletions(
        text: String,
        cursorOffset: Int,
        language: CodeLanguage,
        maxItems: Int = 14,
    ): List<CompletionItem> {
        val token = extractTokenBeforeCursor(text, cursorOffset)
        if (token.isEmpty()) return emptyList()

        val safeCursor = cursorOffset.coerceIn(0, text.length)
        val lineStart = if (safeCursor <= 0) 0 else text.lastIndexOf('\n', safeCursor - 1).let { if (it < 0) 0 else it + 1 }
        val baseIndent = text.substring(lineStart, safeCursor)
            .takeWhile { it == ' ' || it == '\t' }

        val results = mutableListOf<CompletionItem>()
        val seenLabels = hashSetOf<String>()

        // 1. Live Emmet expansion preview if applicable
        val emmetExp = EmmetExpander.expand(token, language, baseIndent)
        if (emmetExp != null && emmetExp.text != token) {
            val preview = emmetExp.text.lines().firstOrNull()?.take(36).orEmpty()
            results += CompletionItem(
                label = token,
                detail = "Emmet → $preview",
                kind = CompletionKind.EMMET,
                insertText = emmetExp.text,
                cursorOffsetInInsert = emmetExp.cursorOffsetInText,
                replaceLength = token.length,
            )
            seenLabels += "emmet:$token"
        }

        // 2. User-added Custom Language Packs for this language (highest priority after Emmet)
        val customPacks = CustomLanguagePackStore.enabledPacksFor(language)
        for (pack in customPacks) {
            for (snip in pack.snippets) {
                if (snip.prefix.startsWith(token, ignoreCase = true) && seenLabels.add("custom_snip:${snip.prefix}")) {
                    val expanded = VsCodeSnippetLibrary.resolveExpansion(snip.body, baseIndent)
                    results += CompletionItem(
                        label = snip.prefix,
                        detail = "${pack.name} • ${snip.title}",
                        kind = CompletionKind.SNIPPET,
                        insertText = expanded.text,
                        cursorOffsetInInsert = expanded.cursorOffsetInText,
                        replaceLength = token.length,
                    )
                }
            }
            for (sym in pack.symbols) {
                if (sym.startsWith(token, ignoreCase = true) && seenLabels.add("custom_sym:$sym")) {
                    results += CompletionItem(
                        label = sym,
                        detail = "حزمة ${pack.name}",
                        kind = CompletionKind.FUNCTION,
                        insertText = sym,
                        replaceLength = token.length,
                    )
                }
            }
        }

        // 3. Matching VS Code Snippets for current language
        val snippets = VsCodeSnippetLibrary.snippetsForLanguage(language)
            .filter { it.prefix.startsWith(token, ignoreCase = true) }
        for (snip in snippets) {
            val key = "snip:${snip.prefix}"
            if (seenLabels.add(key)) {
                val expanded = VsCodeSnippetLibrary.resolveExpansion(snip.body, baseIndent)
                results += CompletionItem(
                    label = snip.prefix,
                    detail = snip.title,
                    kind = CompletionKind.SNIPPET,
                    insertText = expanded.text,
                    cursorOffsetInInsert = expanded.cursorOffsetInText,
                    replaceLength = token.length,
                )
            }
        }

        // 4. Live document symbols (variables, functions, classes, CSS vars)
        val docSymbols = extractDocumentSymbols(text, language)
        for ((sym, kind) in docSymbols) {
            if (sym != token && sym.startsWith(token, ignoreCase = true) && seenLabels.add(sym)) {
                results += CompletionItem(
                    label = sym,
                    detail = if (kind == CompletionKind.VARIABLE) "متغير في الملف" else "معرّف في الملف",
                    kind = kind,
                    insertText = sym,
                    replaceLength = token.length,
                )
            }
        }

        // 5. Expanded built-in language dictionaries
        val dict: List<Triple<String, String, CompletionKind>> = when (language) {
            CodeLanguage.PHP -> PHP_FUNCTIONS.map { Triple(it.first, it.second, CompletionKind.FUNCTION) } +
                HTML_TAGS_AND_ATTRS.map { Triple(it.first, it.second, CompletionKind.TAG) }
            CodeLanguage.HTML -> HTML_TAGS_AND_ATTRS.map { Triple(it.first, it.second, CompletionKind.TAG) }
            CodeLanguage.CSS -> CSS_PROPERTIES.map { Triple(it.first, it.second, CompletionKind.PROPERTY) }
            CodeLanguage.JAVASCRIPT -> JS_SYMBOLS.map { Triple(it.first, it.second, CompletionKind.FUNCTION) }
            CodeLanguage.SQL -> SQL_SYMBOLS.map { Triple(it.first, it.second, CompletionKind.KEYWORD) }
            CodeLanguage.JSON -> JSON_SYMBOLS.map { Triple(it.first, it.second, CompletionKind.PROPERTY) }
            else -> emptyList()
        }

        for ((label, detail, kind) in dict) {
            if (label.startsWith(token, ignoreCase = true) && seenLabels.add(label)) {
                val isTagName = kind == CompletionKind.TAG && !label.contains('=') && !label.startsWith("data-")
                val insert = if (isTagName && language == CodeLanguage.HTML && !text.substring(0, cursorOffset.coerceIn(0, text.length)).endsWith("<$token")) {
                    if (label in VOID_HTML_TAGS) "<$label >" else "<$label></$label>"
                } else {
                    label
                }
                val offset = if (insert.contains("></")) insert.indexOf("></") + 1 else insert.length
                results += CompletionItem(
                    label = label,
                    detail = detail,
                    kind = kind,
                    insertText = insert,
                    cursorOffsetInInsert = offset,
                    replaceLength = token.length,
                )
            }
        }

        return results.take(maxItems)
    }

    fun applyCompletion(current: TextFieldValue, item: CompletionItem): TextFieldValue {
        val cursor = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(cursor, current.text.length)
        val replaceStart = (cursor - item.replaceLength).coerceIn(0, cursor)
        val updated = current.text.substring(0, replaceStart) + item.insertText + current.text.substring(end)
        val newCursor = (replaceStart + item.cursorOffsetInInsert).coerceIn(0, updated.length)
        return TextFieldValue(text = updated, selection = TextRange(newCursor))
    }

    private fun extractDocumentSymbols(text: String, language: CodeLanguage): List<Pair<String, CompletionKind>> {
        val out = linkedMapOf<String, CompletionKind>()
        if (text.length > 35_000) return emptyList()
        when (language) {
            CodeLanguage.PHP -> {
                Regex("""\$[a-zA-Z_][a-zA-Z0-9_]*""").findAll(text).forEach {
                    out.putIfAbsent(it.value, CompletionKind.VARIABLE)
                }
                Regex("""function\s+([a-zA-Z_][a-zA-Z0-9_]*)""").findAll(text).forEach {
                    out.putIfAbsent(it.groupValues[1] + "(", CompletionKind.FUNCTION)
                }
                Regex("""class\s+([A-Z][a-zA-Z0-9_]*)""").findAll(text).forEach {
                    out.putIfAbsent(it.groupValues[1], CompletionKind.CLASS)
                }
            }
            CodeLanguage.JAVASCRIPT -> {
                Regex("""\b(?:const|let|var)\s+([a-zA-Z_$][a-zA-Z0-9_$]*)""").findAll(text).forEach {
                    out.putIfAbsent(it.groupValues[1], CompletionKind.VARIABLE)
                }
                Regex("""function\s+([a-zA-Z_$][a-zA-Z0-9_$]*)""").findAll(text).forEach {
                    out.putIfAbsent(it.groupValues[1] + "(", CompletionKind.FUNCTION)
                }
            }
            CodeLanguage.CSS -> {
                Regex("""--[a-zA-Z0-9_-]+""").findAll(text).forEach {
                    out.putIfAbsent("var(${it.value})", CompletionKind.VARIABLE)
                }
            }
            else -> Unit
        }
        return out.entries.map { it.key to it.value }
    }

    /**
     * Auto-closes brackets, quotes, and HTML tags when typing a single character.
     */
    fun applyAutoClose(
        previous: TextFieldValue,
        next: TextFieldValue,
        language: CodeLanguage,
    ): TextFieldValue {
        if (next.text.length != previous.text.length + 1) return next
        val cursor = next.selection.start
        if (!next.selection.collapsed || cursor <= 0 || cursor > next.text.length) return next

        val inserted = next.text[cursor - 1]
        val charAfter = next.text.getOrNull(cursor)

        // 1. Pair auto-close: (), {}, [], "", '', ``
        val pair = when (inserted) {
            '(' -> ')'
            '{' -> '}'
            '[' -> ']'
            '"' -> '"'
            '\'' -> '\''
            '`' -> '`'
            else -> null
        }
        if (pair != null) {
            // Avoid doubling quotes right next to alphanumeric chars or an existing closing quote
            if ((inserted == '"' || inserted == '\'' || inserted == '`') &&
                (charAfter == inserted || (cursor >= 2 && next.text[cursor - 2].isLetterOrDigit()))
            ) {
                return next
            }
            val updated = next.text.substring(0, cursor) + pair + next.text.substring(cursor)
            return TextFieldValue(text = updated, selection = TextRange(cursor))
        }

        // 2. HTML / PHP-HTML closing tag auto-insert when typing '>'
        if (inserted == '>' && (language == CodeLanguage.HTML || language == CodeLanguage.PHP)) {
            val before = next.text.substring(0, cursor)
            // Skip PHP closing tag ?>, arrow operators -> / =>, and self-closing />
            if (before.endsWith("?>") || before.endsWith("->") || before.endsWith("=>") || before.endsWith("/>")) {
                return next
            }
            val openIdx = before.lastIndexOf('<')
            if (openIdx >= 0) {
                val tagHeader = before.substring(openIdx + 1, cursor - 1)
                if (tagHeader.startsWith("/") || tagHeader.startsWith("!") || tagHeader.startsWith("?")) {
                    return next
                }
                val tagName = Regex("""^([a-zA-Z][a-zA-Z0-9-]*)""").find(tagHeader)?.groupValues?.get(1)?.lowercase()
                if (tagName != null && tagName !in VOID_HTML_TAGS) {
                    val closing = "</$tagName>"
                    if (!next.text.substring(cursor).startsWith(closing)) {
                        val updated = next.text.substring(0, cursor) + closing + next.text.substring(cursor)
                        return TextFieldValue(text = updated, selection = TextRange(cursor))
                    }
                }
            }
        }

        return next
    }

    /**
     * Deterministic multi-language code formatter (PHP, HTML, CSS, JS, JSON, SQL).
     */
    fun formatCode(code: String, language: CodeLanguage, tabSize: Int = 4): String {
        val indentUnit = " ".repeat(tabSize.coerceIn(2, 8))
        val normalized = code.replace("\r\n", "\n").replace("\r", "\n")
        return when (language) {
            CodeLanguage.JSON -> formatJson(normalized, indentUnit)
            CodeLanguage.HTML -> formatHtml(normalized, indentUnit)
            CodeLanguage.CSS, CodeLanguage.JAVASCRIPT, CodeLanguage.PHP -> formatBraceLanguage(normalized, indentUnit)
            CodeLanguage.SQL -> normalized.lines().joinToString("\n") { it.trimEnd() }.trimEnd() + "\n"
            CodeLanguage.PLAIN -> normalized.lines().joinToString("\n") { it.trimEnd() }
        }
    }

    private fun formatBraceLanguage(code: String, indentUnit: String): String {
        val out = mutableListOf<String>()
        var depth = 0
        for (rawLine in code.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (out.lastOrNull()?.isNotEmpty() == true) out += ""
                continue
            }
            val leadingClose = trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")") ||
                trimmed.startsWith("<?php end") || trimmed.startsWith("<?php else")
            if (leadingClose && depth > 0) depth--

            out += indentUnit.repeat(depth) + trimmed

            val opens = countUnquotedChar(trimmed, '{')
            val closes = countUnquotedChar(trimmed, '}')
            val net = opens - closes
            depth = if (leadingClose) {
                (depth + net + 1).coerceAtLeast(0)
            } else {
                (depth + net).coerceAtLeast(0)
            }
        }
        return out.joinToString("\n").trimEnd() + "\n"
    }

    private fun formatHtml(code: String, indentUnit: String): String {
        val out = mutableListOf<String>()
        var depth = 0
        for (rawLine in code.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (out.lastOrNull()?.isNotEmpty() == true) out += ""
                continue
            }
            val isClosingLine = trimmed.startsWith("</")
            if (isClosingLine && depth > 0) depth--

            out += indentUnit.repeat(depth) + trimmed

            val openMatch = Regex("""^<([a-zA-Z][a-zA-Z0-9-]*)\b[^>]*>$""").matchEntire(trimmed)
            if (openMatch != null) {
                val tag = openMatch.groupValues[1].lowercase()
                val selfClosing = trimmed.endsWith("/>") || tag in VOID_HTML_TAGS
                if (!selfClosing) depth++
            }
        }
        return out.joinToString("\n").trimEnd() + "\n"
    }

    private fun formatJson(code: String, indentUnit: String): String {
        val sb = StringBuilder()
        var depth = 0
        var inString = false
        var escaped = false
        for (ch in code) {
            if (inString) {
                sb.append(ch)
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                continue
            }
            when (ch) {
                '"' -> {
                    inString = true
                    sb.append(ch)
                }
                '{', '[' -> {
                    depth++
                    sb.append(ch).append('\n').append(indentUnit.repeat(depth))
                }
                '}', ']' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    sb.append('\n').append(indentUnit.repeat(depth)).append(ch)
                }
                ',' -> sb.append(",\n").append(indentUnit.repeat(depth))
                ':' -> sb.append(": ")
                ' ', '\t', '\n', '\r' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim() + "\n"
    }

    private fun countUnquotedChar(line: String, target: Char): Int {
        var inSingle = false
        var inDouble = false
        var count = 0
        for (i in line.indices) {
            val c = line[i]
            val prev = if (i > 0) line[i - 1] else ' '
            if (c == '\'' && !inDouble && prev != '\\') inSingle = !inSingle
            else if (c == '"' && !inSingle && prev != '\\') inDouble = !inDouble
            else if (!inSingle && !inDouble && c == target) count++
        }
        return count
    }
}
