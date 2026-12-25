'use strict';

const I18N = {
  ar: {
    clinic: 'عيادة', tagline: 'برنامج الأطباء الخواص الموحد — EL GOLEA DEV',
    username: 'اسم المستخدم', password: 'كلمة المرور', fullName: 'الاسم الكامل',
    login: 'تسجيل الدخول', logout: 'خروج',
    setupNote: 'أول تشغيل: أنشئ حساب الطبيب المسؤول عن هذه العيادة.',
    createDoctor: 'إنشاء حساب الطبيب',
    dashboard: 'لوحة القيادة', users: 'المستخدمون', accessLog: 'سجل الدخول', modules: 'الوحدات',
    currentUser: 'المستخدم الحالي', activeModules: 'الوحدات المفعّلة', ofModules: 'من أصل 4 وحدات',
    language: 'اللغة', interfaceLang: 'لغة الواجهة', modulesStatus: 'حالة الوحدات',
    addUser: 'إضافة مستخدم', role: 'الدور', status: 'الحالة', actions: 'إجراءات',
    time: 'الوقت', action: 'الإجراء', target: 'الهدف', result: 'النتيجة',
    roleDoctor: 'طبيب', roleReception: 'استقبال', roleAssistant: 'مساعد',
    save: 'حفظ', cancel: 'إلغاء',
    active: 'مفعّل', inactive: 'معطّل', enabled: 'مفعّلة', disabled: 'معطّلة',
    activate: 'تفعيل', deactivate: 'تعطيل',
    modulesNote: 'أعلام الترخيص مرآة محلية لمصدر الحقيقة DeveloperCenter.',
    loginFailed: 'بيانات الدخول غير صحيحة.', genericError: 'حدث خطأ، حاول مجدداً.',
    usernameTaken: 'اسم المستخدم مستعمل من قبل.',
    patients: 'المرضى', newPatient: 'مريض جديد', editPatient: 'تعديل مريض',
    searchPatients: 'بحث بالاسم، الهاتف أو رقم الملف…', search: 'بحث',
    fileNo: 'رقم الملف', lastName: 'اللقب', firstName: 'الاسم',
    birthDate: 'تاريخ الميلاد', age: 'العمر', sex: 'الجنس', male: 'ذكر', female: 'أنثى',
    phone: 'الهاتف', phone2: 'هاتف ثانٍ', wilaya: 'الولاية', commune: 'البلدية', address: 'العنوان',
    coverage: 'التغطية', coverageNone: 'بدون تغطية', coverageNo: 'رقم التغطية',
    bloodGroup: 'فصيلة الدم', allergies: 'الحساسيات', chronicNotes: 'سوابق وأمراض مزمنة',
    secretNotes: 'ملاحظات سرية (الطبيب فقط)',
    back: 'رجوع', view: 'عرض', edit: 'تعديل', delete: 'حذف',
    confirmDeletePatient: 'حذف هذا المريض؟ (حذف منطقي — يبقى السجل في قاعدة البيانات)',
    noPatients: 'لا يوجد مرضى.', personalInfo: 'المعلومات الشخصية',
    coverageInfo: 'التغطية الصحية', medicalBackground: 'السوابق والحساسيات',
    years: 'سنة', dash: '—',
    visits: 'الأجندة وقاعة الانتظار', bookAppointment: 'حجز موعد', walkIn: 'وصول بدون موعد',
    addToQueue: 'إضافة إلى الطابور', patient: 'المريض', visitDate: 'تاريخ الموعد',
    appointmentTime: 'وقت الموعد', arrivalTime: 'وقت الوصول', reason: 'السبب',
    queueNo: 'رقم الطابور', waitingRoomNow: 'قاعة الانتظار الآن', todayAppointments: 'مواعيد اليوم',
    finishedToday: 'المنتهية', queueEmpty: 'قاعة الانتظار فارغة.',
    noAppointments: 'لا مواعيد في هذا اليوم.', noFinished: 'لا زيارات منتهية بعد.',
    prevDay: 'اليوم السابق', nextDay: 'اليوم التالي', today: 'اليوم', refresh: 'تحديث',
    checkIn: 'تسجيل وصول', startConsult: 'بدء الفحص', finishVisit: 'إنهاء',
    markNoShow: 'غائب', cancelVisit: 'إلغاء',
    statusBooked: 'محجوز', statusWaiting: 'منتظر', statusInConsult: 'في الفحص',
    statusDone: 'منتهٍ', statusNoShow: 'غائب', statusCancelled: 'ملغي',
    typeWalkIn: 'بدون موعد', typeAppointment: 'موعد',
    choosePatient: 'اختر المريض أولاً من نتائج البحث.',
    consultSheet: 'ورقة الفحص', complaint: 'الشكوى', clinicalExam: 'الفحص السريري',
    diagnosis: 'التشخيص', treatmentPlan: 'الخطة / التوجيهات', vitals: 'العلامات الحيوية',
    temperature: 'الحرارة', bloodPressure: 'الضغط', pulse: 'النبض', weight: 'الوزن', height: 'الطول',
    saveSheet: 'حفظ ورقة الفحص', savedOk: 'تم الحفظ',
    visitHistory: 'سجل الزيارات', noHistory: 'لا زيارات بعد.',
    hasSheet: 'يوجد فحص', openSheet: 'ورقة الفحص',
    attachments: 'المرفقات', uploadFile: 'رفع ملف (PDF أو صورة، 10MB كحد أقصى)',
    fileName: 'اسم الملف', size: 'الحجم', noAttachments: 'لا مرفقات.', download: 'تنزيل',
    uploadOk: 'تم رفع الملف.', uploadFailed: 'تعذّر الرفع (النوع أو الحجم غير مسموح).',
    confirmDeleteAttachment: 'حذف هذا المرفق؟',
    drugs: 'قائمة الأدوية', addDrug: 'إضافة دواء', editDrug: 'تعديل دواء',
    drugsNote: 'القائمة الوطنية يديرها الطبيب: إضافة وتعديل وتعطيل — التعطيل لا يحذف الدواء من الوصفات القديمة.',
    searchDrugs: 'بحث بالاسم العلمي (DCI) أو التجاري…',
    brandName: 'الاسم التجاري', drugForm: 'الشكل', drugDosage: 'التركيز',
    defaultInstructions: 'تعليمات افتراضية', noDrugs: 'القائمة فارغة.',
    confirmDeactivateDrug: 'تعطيل هذا الدواء؟ (يبقى في القائمة والوصفات القديمة)',
    prescription: 'الوصفة', addItem: 'إضافة دواء', freeText: 'نص حر',
    dosage: 'التركيز', frequency: 'الجرعة', duration: 'المدة', quantity: 'الكمية',
    instructions: 'تعليمات', savePrescription: 'حفظ الوصفة',
    printA5: 'طباعة A5', printA4: 'طباعة A4', print: 'طباعة',
    printConsultation: 'طباعة الفحص', printedAt: 'طُبع في',
    rxNeedsItem: 'أضف دواءً واحداً على الأقل (من القائمة أو نص حر).',
    rxChooseDrug: 'اختر الدواء من نتائج البحث أو فعّل «نص حر» واكتب الاسم.',
    previousPrescriptions: 'الوصفات السابقة', noPrescriptions: 'لا وصفات بعد.',
    itemsCount: 'أدوية', printedCount: 'طُبعت',
    represcribe: 'إعادة وصف', targetConsultation: 'الفحص الهدف (اليوم)',
    noTargetConsultation: 'لا يوجد فحص مفتوح اليوم لهذا المريض — ابدأ فحصاً من قاعة الانتظار أولاً.',
    represcribeOk: 'أُعيد وصفها في الفحص المختار.',
    clinicSettings: 'إعدادات العيادة', clinicName: 'اسم العيادة', doctorName: 'اسم الطبيب',
    specialty: 'التخصص', defaultFee: 'رسم الفحص الافتراضي (دج)',
    prescriptionHeader: 'رأس الوصفة', prescriptionFooter: 'تذييل الوصفة',
    clinicHours: 'أوقات العمل', prescriptionTemplate: 'قالب طباعة الوصفة',
    templateClassic: 'عادية', templateLuxe: 'فاخرة',
    clinicLogo: 'شعار العيادة', logoNone: 'لا يوجد شعار مرفوع',
    logoNote: 'صورة PNG أو JPG حتى 2MB — تظهر في ترويسة قالب الوصفة الفاخر.',
    uploadLogo: 'رفع شعار', removeLogo: 'إزالة الشعار',
    logoUploadFailed: 'فشل رفع الشعار (PNG أو JPG حتى 2MB فقط).',
    bookingLink: 'رابط الحجز العمومي', noBookingLinkYet: 'لا يوجد رابط بعد — جدّده لإنشاء واحد',
    bookingLinkNote: 'شارك هذا الرابط مع مرضاك ليحجزوا مواعيدهم بأنفسهم. تجديد الرابط يُبطل الرابط القديم فوراً.',
    copyLink: 'نسخ الرابط', copied: 'تم نسخ الرابط ✓', regenerateLink: 'تجديد الرابط',
    regenerateLinkConfirm: 'تجديد الرابط يُبطل الرابط الحالي فوراً — كل من يحمل الرابط القديم لن يستطيع الحجز به. متابعة؟',
    bookingPublic: 'حجز عمومي',
    commsSettings: 'التواصل والرسائل',
    commsNote: 'تُرسل الرسائل من الخادم فقط. الرموز والمفاتيح لا تظهر أبداً بعد حفظها — يُعرض فقط أنها محفوظة مع آخر 4 أرقام.',
    waEnabled: 'تفعيل واتساب', waPhoneNumberId: 'معرّف رقم الهاتف', waAccessToken: 'رمز الوصول',
    waTplConfirmation: 'قالب التأكيد', waTplReminder: 'قالب التذكير', waTplDelay: 'قالب التأخير', waTplLang: 'لغة القوالب',
    smsEnabled: 'تفعيل SMS', smsApiUrl: 'رابط واجهة SMS', smsApiKey: 'مفتاح واجهة SMS', smsSenderId: 'اسم مرسل SMS',
    secretSaved: 'محفوظ', secretNotSet: 'غير مضبوط', clearSecret: 'مسح المحفوظ',
    commsSaved: 'تم حفظ إعدادات التواصل ✓',
    testSendTitle: 'إرسال تجريبي', channelWhatsApp: 'واتساب', channelSms: 'SMS',
    testPhone: 'رقم هاتف التجربة', sendTest: 'إرسال تجريبي',
    testSent: 'تم الإرسال بنجاح ✓', testFailed: 'فشل الإرسال',
    messages: 'الرسائل', msgAll: 'الكل', msgTime: 'الوقت', msgChannel: 'القناة', msgKind: 'النوع',
    msgDetail: 'التفاصيل', msgResend: 'إعادة إرسال', noMessages: 'لا رسائل بعد.',
    msgKindTEST: 'تجريبية', msgKindCONFIRMATION: 'تأكيد', msgKindREMINDER: 'تذكير',
    msgKindDELAY: 'تأخير', msgKindMANUAL: 'يدوية',
    msgStatusQUEUED: 'في الانتظار', msgStatusSENT: 'أُرسلت', msgStatusFAILED: 'فشلت',
    sendConfirm: 'تأكيد', confirmSentOk: 'تم إرسال التأكيد ✓', confirmSentFailed: 'فشل إرسال التأكيد',
    delayNotify: 'إشعار تأخير', delayMinutes: 'التأخير (دقائق)', delaySend: 'إرسال الإشعار',
    msgTargeted: 'المستهدفون', msgSent: 'أُرسلت', msgFailed: 'فشلت', msgSkipped: 'تم تخطيهم',
    cash: 'الصندوق', newPayment: 'دفع جديد', receiptNo: 'رقم الوصل',
    amountDue: 'المستحق (دج)', amountPaid: 'المقبوض (دج)',
    freeControle: 'متابعة مجانية (بدون رسم)', balance: 'الرصيد',
    totalDue: 'مجموع المستحق (دج)', totalPaid: 'مجموع المقبوض (دج)', balanceAfter: 'الرصيد بعده (دج)',
    receiptsCount: 'عدد الإيصالات', closingStatus: 'حالة الإغلاق',
    closed: 'مُغلق', notClosed: 'غير مُغلق', closeDay: 'إغلاق اليوم',
    closeDayNote: 'عدّ النقد الموجود في الصندوق وأدخل مجموعه: يُقبل الإغلاق فقط إذا طابق مجموع إيصالات اليوم تماماً، وأي فرق يرفضه النظام ويعرضه.',
    countedCash: 'النقد المعدود (دج)', closeTheDay: 'إغلاق اليوم', receivedBy: 'استلمها',
    visitOptional: 'الزيارة (اختياري)', noVisitOption: '— بدون زيارة —', issueReceipt: 'إصدار الوصل',
    noPayments: 'لا دفعات بعد.', payChoosePatient: 'اختر المريض أولاً من نتائج البحث.',
    balanceBefore: 'رصيد المريض الحالي', balanceAfterPreview: 'الرصيد بعد هذا الدفع',
    dayClosedError: 'هذا اليوم مُغلق: لا يمكن إصدار دفعات جديدة.',
    overpaymentError: 'المقبوض أكبر من مجموع ما يدين به المريض.',
    freeControleDueError: 'المتابعة المجانية لا تحمل رسماً.',
    differenceIs: 'الفرق', printReceipt: 'طباعة الوصل', feeWord: 'الرسم', currency: 'دج',
    reports: 'التقارير', reportDay: 'يوم', reportMonth: 'شهر',
    prevPeriod: 'السابق', nextPeriod: 'التالي', currentPeriod: 'الفترة الحالية',
    repVisits: 'زيارات الفترة', repNewPatients: 'مرضى جدد',
    repConsultations: 'فحوصات', repPrescriptions: 'وصفات',
    noShowRate: 'نسبة الغياب', noShowOf: 'من مواعيد مؤهلة',
    outstandingNow: 'الرصيد المستحق الحالي (كل الفترات)',
    statusBreakdown: 'توزيع الحالات', daysBreakdown: 'تفصيل أيام الشهر',
    repCount: 'العدد', repDate: 'التاريخ',
    backups: 'النسخ الاحتياطي',
    backupsNote: 'نسخة محلية تلقائية كل ليلة 23:30 داخل مجلد البرنامج (تُحفظ آخر 14 نسخة). التصدير المشفّر بكلمة سرّك هو ما يخرج من العيادة — احفظ كلمة السر: فقدانها يعني فقدان النسخة نهائياً.',
    backupCount: 'عدد النسخ المحلية', backupLast: 'آخر نسخة', backupTotalSize: 'مجموع الحجم',
    backupNow: 'نسخ احتياطي الآن', backupExport: 'تصدير مشفّر', backupImport: 'استيراد / استعادة',
    backupKind: 'النوع', backupKindAUTO: 'تلقائية', backupKindMANUAL: 'يدوية',
    backupKindEXPORT: 'تصدير مشفّر', backupKindIMPORT: 'استيراد',
    backupEncryption: 'التشفير', backupEncrypted: 'مشفّرة', backupPlain: 'غير مشفّرة',
    backupFile: 'الملف', noBackups: 'لا نسخ بعد.',
    backupPruned: 'محذوفة (تقليم)', backupNotStored: 'لا نسخة على الخادم',
    backupCreated: 'تم إنشاء النسخة الاحتياطية.', backupDeleted: 'حُذفت النسخة.',
    confirmDeleteBackup: 'حذف هذه النسخة الاحتياطية نهائياً؟',
    exportWarn: 'تُشفَّر النسخة بـ AES-256 بكلمة السر التي تختارها. لا تُحفظ أي نسخة على الخادم، ولا توجد طريقة لاسترجاع النسخة إن نسيت كلمة السر.',
    exportPassword: 'كلمة سر النسخة (8 أحرف على الأقل)', exportPasswordConfirm: 'تأكيد كلمة السر',
    passwordTooShort: 'كلمة السر قصيرة: 8 أحرف على الأقل.',
    passwordsMismatch: 'كلمتا السر غير متطابقتين.',
    exportDone: 'تم تنزيل النسخة المشفّرة.',
    importWarn: 'تحذير: الاستعادة تستبدل كل البيانات الحالية ببيانات النسخة المستوردة بعد إعادة تشغيل البرنامج. البيانات الحالية تبقى محفوظة كنسخة أمان داخل مجلد البرنامج.',
    importFile: 'ملف النسخة المشفّرة (.clinicbak)',
    importConfirm: 'أفهم أن الاستعادة ستستبدل البيانات الحالية بعد إعادة التشغيل',
    importStage: 'تحضير الاستعادة', importStaged: 'حُضّرت الاستعادة — أعد تشغيل البرنامج لإتمامها.',
    importDecryptFailed: 'تعذّر فكّ التشفير: كلمة السر خاطئة أو الملف تالف.',
    importInvalid: 'هذا الملف ليس نسخة ClinicPro مشفّرة صالحة.',
    importPendingExists: 'توجد استعادة مُحضّرة أصلاً — أعد التشغيل أو ألغها أولاً.',
    restorePendingTitle: 'استعادة مُجدولة بانتظار إعادة التشغيل',
    restorePendingNote: 'أعد تشغيل البرنامج لإتمام الاستعادة — ستُستبدل كل البيانات الحالية ببيانات النسخة المستوردة، وتبقى البيانات الحالية محفوظة كنسخة أمان.',
    cancelRestore: 'إلغاء الاستعادة', restoreCancelled: 'أُلغيت الاستعادة المُحضّرة.',
    backupDownload: 'تنزيل',
    dentalChart: 'مخطط الأسنان', dentition: 'نوع الأسنان',
    dentitionAdult: 'بالغ', dentitionChild: 'طفل',
    tooth: 'السن', toothCondition: 'الحالة', toothNote: 'ملاحظة',
    clearTooth: 'مسح الحالة', dentalHistory: 'سجل تغييرات الأسنان',
    noDentalHistory: 'لا تغييرات بعد.', dentalShowAll: 'عرض كل الأسنان',
    dentalSelectTooth: 'اختر سناً من المخطط لعرض حالته وتعديلها.',
    condHealthy: 'سليم', condCaries: 'تسوس', condFilled: 'محشو', condCrown: 'تاج',
    condRootCanal: 'علاج عصب', condImplant: 'زرعة', condBridge: 'جسر',
    condMissing: 'مفقود', condExtracted: 'مخلوع', condFracture: 'كسر',
    condOther: 'أخرى', condCleared: 'ممسوح', condNone: 'بدون حالة',
    treatmentPlans: 'خطط العلاج', planTitle: 'عنوان الخطة',
    planTooth: 'السنّ المعني (اختياري)', addPlan: 'إضافة خطة', noPlans: 'لا خطط علاج بعد.',
    planActive: 'جارية', planCompleted: 'مكتملة', planCancelled: 'ملغاة',
    planTotal: 'الإجمالي', planBilled: 'المفوتر', planCollected: 'المحصّل', planRemaining: 'الباقي',
    addStage: 'إضافة مرحلة', stageTitle: 'عنوان المرحلة', stagePrice: 'السعر (دج)',
    stageWork: 'حالة العمل', stagePay: 'حالة الدفع',
    stagePlanned: 'مخططة', stageDone: 'منجزة', stageBilled: 'مفوترة',
    payUnbilled: 'غير مفوترة', payUnpaid: 'غير مدفوعة', payPartial: 'جزئية', payPaid: 'مدفوعة',
    markDone: 'إتمام العمل', billStage: 'فوترة', completePlan: 'إتمام الخطة', cancelPlan: 'إلغاء الخطة',
    confirmBillStage: 'فوترة هذه المرحلة بمبلغ', confirmCancelPlan: 'إلغاء هذه الخطة؟ المستحقات المفوترة تبقى مستحقة.',
    confirmCompletePlan: 'إتمام هذه الخطة؟', confirmDeleteStage: 'حذف هذه المرحلة؟',
    planHasUnbilled: 'لا يمكن إتمام الخطة: توجد مراحل غير مفوترة.',
    stageNotDoneYet: 'أتمم عمل المرحلة أولاً قبل فوترتها.',
    treatmentStageOptional: 'مرحلة علاج (اختياري)', noStageOption: '— بدون مرحلة —',
    lab: 'المخبر', labWorks: 'أعمال المخبر', newLabWork: 'عمل مخبر جديد', addLabWork: 'تسجيل الإرسال',
    labName: 'المخبر', labWorkDesc: 'العمل', labSentDate: 'أُرسل', labExpectedDate: 'المتوقع',
    labReceivedDate: 'استُلم', labNotes: 'ملاحظات', noLabWorks: 'لا أعمال مخبر بعد.',
    labAtLab: 'عند المخبر', labOverdueCount: 'متأخرة', labReceivedToday: 'مستلمة اليوم',
    labFilterAll: 'الكل', labFilterSent: 'عند المخبر', labFilterOverdue: 'متأخرة', labFilterReceived: 'المستلمة',
    labStatusSent: 'عند المخبر', labStatusReceived: 'مستلمة', labStatusOverdue: 'متأخرة',
    receiveLabWork: 'استلام', confirmDeleteLabWork: 'حذف هذا العمل؟ (ممكن فقط وهو عند المخبر)',
    labInvalidDates: 'تواريخ غير متسقة: التاريخ المتوقع أو الاستلام قبل الإرسال.',
    labLockedMsg: 'هذا العمل مستلم: لا يمكن تعديله ولا حذفه.', labInvalidTooth: 'رقم سنّ غير صالح.',
    casePhotos: 'صور الحالة', photosBefore: 'قبل', photosAfter: 'بعد', addPhoto: 'إضافة صورة',
    specialtySheets: 'ورقات التخصصات', newSheet: 'ورقة جديدة', createSheet: 'إنشاء ورقة جديدة',
    sheetNameAr: 'الاسم بالعربية', sheetNameFr: 'الاسم بالفرنسية', sheetActive: 'مفعّلة',
    sheetCode: 'الرمز', sheetBuiltin: 'مضمّنة', sheetCustom: 'مخصصة', fieldsCount: 'عدد الحقول',
    selectSheetHint: 'اختر ورقة لتعديل حقولها.', sheetFields: 'حقول الورقة',
    addField: 'إضافة حقل', editField: 'تعديل الحقل', deleteSheet: 'حذف الورقة',
    fieldKey: 'مفتاح الحقل', fieldLabelAr: 'التسمية بالعربية', fieldLabelFr: 'التسمية بالفرنسية',
    fieldType: 'النوع', fieldUnit: 'الوحدة', fieldRequired: 'إلزامي', fieldOptions: 'الخيارات',
    optionValue: 'القيمة', addOption: 'إضافة خيار', noFields: 'لا حقول بعد.',
    ftText: 'نص', ftNumber: 'رقم', ftTextarea: 'نص طويل', ftSelect: 'قائمة اختيار',
    ftCheckbox: 'خانة اختيار', ftDate: 'تاريخ',
    confirmDeleteSheet: 'حذف هذه الورقة وكل حقولها؟', confirmDeleteField: 'حذف هذا الحقل؟',
    sheetErrDuplicateKey: 'مفتاح الحقل مستعمل في هذه الورقة.', sheetErrInvalidKey: 'مفتاح غير صالح: أحرف لاتينية صغيرة وأرقام وشرطة سفلية، يبدأ بحرف.',
    sheetErrOptions: 'قائمة الاختيار تحتاج خياراً واحداً على الأقل بقيمة غير فارغة وغير مكررة.',
    sheetErrKeyImmutable: 'مفتاح الحقل ثابت لا يمكن تغييره.',
    chooseSheet: 'اختر ورقة…', fillSheetBtn: 'تعبئة ورقة',
    yesVal: 'نعم', noVal: 'لا',
    confirmDeleteFilled: 'حذف هذه الورقة المعبأة من هذا الفحص؟',
    filledSheetSaved: 'تم حفظ الورقة.', noSheetToAdd: 'كل الورقات المفعّلة معبأة في هذا الفحص.',
    sheetFillErrRequired: 'حقل إلزامي ناقص', sheetFillErrNumber: 'قيمة رقمية غير صالحة',
    sheetFillErrDate: 'تاريخ غير صالح', sheetFillErrOption: 'خيار غير صالح',
    sheetFillErrCheckbox: 'قيمة خانة اختيار غير صالحة',
    sheetFillErrAttached: 'هذه الورقة معبأة في هذا الفحص من قبل.',
    sheetFillErrInactive: 'هذه الورقة معطّلة حالياً.',
    noPhotos: 'لا صور بعد.', doctorOnlyPhoto: 'لدى الطبيب', confirmDeletePhoto: 'حذف هذه الصورة؟',
    photoInvalidType: 'صور فقط (JPG أو PNG).', photoInvalidKind: 'اختر قبل أو بعد.',
    medicalAccess: 'إذن الاطلاع الطبي', grantAccess: 'منح الإذن', revokeAccess: 'سحب الإذن',
    grantedState: 'ممنوح', notGrantedState: 'غير ممنوح', grantedByLabel: 'بواسطة',
    grantConfirm: 'سيتمكن هذا المستخدم من الاطلاع على محتوى الفحوصات والورقات المملوءة وتنزيل المرفقات. لن يرى الملاحظات السرية ولن يستطيع تعديل أي محتوى طبي. كل اطلاع يقوم به يُسجَّل. متابعة؟',
    revokeConfirm: 'سحب إذن الاطلاع الطبي عن هذا المستخدم؟ يسري السحب فوراً.',
    moduleNames: { CORE: 'النواة', DENTAL: 'وحدة الأسنان', BOOKING_COMMS: 'الحجز والتواصل', SPECIALTIES: 'ورقات التخصصات' }
  },
  fr: {
    clinic: 'Clinique', tagline: 'Plateforme unifiée des médecins privés — EL GOLEA DEV',
    username: "Nom d'utilisateur", password: 'Mot de passe', fullName: 'Nom complet',
    login: 'Se connecter', logout: 'Déconnexion',
    setupNote: 'Premier démarrage : créez le compte du médecin responsable.',
    createDoctor: 'Créer le compte médecin',
    dashboard: 'Tableau de bord', users: 'Utilisateurs', accessLog: "Journal d'accès", modules: 'Modules',
    currentUser: 'Utilisateur actuel', activeModules: 'Modules activés', ofModules: 'sur 4 modules',
    language: 'Langue', interfaceLang: "Langue de l'interface", modulesStatus: 'État des modules',
    addUser: 'Ajouter un utilisateur', role: 'Rôle', status: 'État', actions: 'Actions',
    time: 'Heure', action: 'Action', target: 'Cible', result: 'Résultat',
    roleDoctor: 'Médecin', roleReception: 'Réception', roleAssistant: 'Assistant',
    save: 'Enregistrer', cancel: 'Annuler',
    active: 'Actif', inactive: 'Inactif', enabled: 'Activé', disabled: 'Désactivé',
    activate: 'Activer', deactivate: 'Désactiver',
    modulesNote: 'Les indicateurs de licence sont un miroir local de DeveloperCenter.',
    loginFailed: 'Identifiants incorrects.', genericError: 'Une erreur est survenue, réessayez.',
    usernameTaken: "Nom d'utilisateur déjà utilisé.",
    patients: 'Patients', newPatient: 'Nouveau patient', editPatient: 'Modifier le patient',
    searchPatients: 'Rechercher par nom, téléphone ou n° de dossier…', search: 'Rechercher',
    fileNo: 'N° dossier', lastName: 'Nom', firstName: 'Prénom',
    birthDate: 'Date de naissance', age: 'Âge', sex: 'Sexe', male: 'Homme', female: 'Femme',
    phone: 'Téléphone', phone2: 'Téléphone 2', wilaya: 'Wilaya', commune: 'Commune', address: 'Adresse',
    coverage: 'Couverture', coverageNone: 'Sans couverture', coverageNo: 'N° de couverture',
    bloodGroup: 'Groupe sanguin', allergies: 'Allergies', chronicNotes: 'Antécédents & maladies chroniques',
    secretNotes: 'Notes secrètes (médecin uniquement)',
    back: 'Retour', view: 'Voir', edit: 'Modifier', delete: 'Supprimer',
    confirmDeletePatient: 'Supprimer ce patient ? (suppression logique — le dossier reste en base)',
    noPatients: 'Aucun patient.', personalInfo: 'Informations personnelles',
    coverageInfo: 'Couverture santé', medicalBackground: 'Antécédents & allergies',
    years: 'ans', dash: '—',
    visits: "Agenda & salle d'attente", bookAppointment: 'Réserver un RDV', walkIn: 'Arrivée sans RDV',
    addToQueue: 'Ajouter à la file', patient: 'Patient', visitDate: 'Date du RDV',
    appointmentTime: 'Heure du RDV', arrivalTime: "Heure d'arrivée", reason: 'Motif',
    queueNo: 'N° de file', waitingRoomNow: "Salle d'attente — maintenant", todayAppointments: 'RDV du jour',
    finishedToday: 'Terminées', queueEmpty: "La salle d'attente est vide.",
    noAppointments: 'Aucun RDV ce jour.', noFinished: 'Aucune visite terminée.',
    prevDay: 'Jour précédent', nextDay: 'Jour suivant', today: "Aujourd'hui", refresh: 'Actualiser',
    checkIn: 'Enregistrer', startConsult: 'Commencer', finishVisit: 'Terminer',
    markNoShow: 'Absent', cancelVisit: 'Annuler',
    statusBooked: 'Réservé', statusWaiting: 'En attente', statusInConsult: 'En consultation',
    statusDone: 'Terminé', statusNoShow: 'Absent', statusCancelled: 'Annulé',
    typeWalkIn: 'Sans RDV', typeAppointment: 'RDV',
    choosePatient: "Choisissez d'abord le patient dans les résultats.",
    consultSheet: 'Fiche de consultation', complaint: 'Plainte', clinicalExam: 'Examen clinique',
    diagnosis: 'Diagnostic', treatmentPlan: 'Plan / conduite à tenir', vitals: 'Constantes',
    temperature: 'Température', bloodPressure: 'Tension', pulse: 'Pouls', weight: 'Poids', height: 'Taille',
    saveSheet: 'Enregistrer la fiche', savedOk: 'Enregistré',
    visitHistory: 'Historique des visites', noHistory: 'Aucune visite.',
    hasSheet: 'Fiche présente', openSheet: 'Fiche de consultation',
    attachments: 'Pièces jointes', uploadFile: 'Ajouter un fichier (PDF ou image, 10 Mo max)',
    fileName: 'Nom du fichier', size: 'Taille', noAttachments: 'Aucune pièce jointe.', download: 'Télécharger',
    uploadOk: 'Fichier ajouté.', uploadFailed: "Échec de l'envoi (type ou taille non autorisé).",
    confirmDeleteAttachment: 'Supprimer cette pièce jointe ?',
    drugs: 'Liste des médicaments', addDrug: 'Ajouter un médicament', editDrug: 'Modifier le médicament',
    drugsNote: 'Le catalogue national est géré par le médecin : ajout, modification, désactivation — la désactivation ne retire pas le médicament des anciennes ordonnances.',
    searchDrugs: 'Rechercher par DCI ou nom commercial…',
    brandName: 'Nom commercial', drugForm: 'Forme', drugDosage: 'Dosage',
    defaultInstructions: 'Instructions par défaut', noDrugs: 'La liste est vide.',
    confirmDeactivateDrug: 'Désactiver ce médicament ? (il reste dans la liste et les anciennes ordonnances)',
    prescription: 'Ordonnance', addItem: 'Ajouter un médicament', freeText: 'Texte libre',
    dosage: 'Dosage', frequency: 'Posologie', duration: 'Durée', quantity: 'Quantité',
    instructions: 'Instructions', savePrescription: "Enregistrer l'ordonnance",
    printA5: 'Imprimer A5', printA4: 'Imprimer A4', print: 'Imprimer',
    printConsultation: 'Imprimer la consultation', printedAt: 'Imprimé le',
    rxNeedsItem: 'Ajoutez au moins un médicament (catalogue ou texte libre).',
    rxChooseDrug: 'Choisissez le médicament dans les résultats ou activez « Texte libre ».',
    previousPrescriptions: 'Ordonnances précédentes', noPrescriptions: 'Aucune ordonnance.',
    itemsCount: 'médicaments', printedCount: 'imprimée',
    represcribe: 'Re-prescrire', targetConsultation: 'Consultation cible (aujourd’hui)',
    noTargetConsultation: 'Aucune consultation ouverte aujourd’hui pour ce patient — commencez-en une depuis la salle d’attente.',
    represcribeOk: 'Ordonnance dupliquée dans la consultation choisie.',
    clinicSettings: 'Paramètres de la clinique', clinicName: 'Nom de la clinique', doctorName: 'Nom du médecin',
    specialty: 'Spécialité', defaultFee: 'Tarif de consultation par défaut (DA)',
    prescriptionHeader: "En-tête de l'ordonnance", prescriptionFooter: "Pied de l'ordonnance",
    clinicHours: 'Horaires de travail', prescriptionTemplate: "Modèle d'impression de l'ordonnance",
    templateClassic: 'Classique', templateLuxe: 'Luxe',
    clinicLogo: 'Logo de la clinique', logoNone: 'Aucun logo téléversé',
    logoNote: "Image PNG ou JPG, 2 Mo max — affichée dans l'en-tête du modèle d'ordonnance luxe.",
    uploadLogo: 'Téléverser le logo', removeLogo: 'Retirer le logo',
    logoUploadFailed: "Échec du téléversement (PNG ou JPG, 2 Mo max).",
    bookingLink: 'Lien de réservation publique', noBookingLinkYet: 'Aucun lien pour le moment — régénérez-en un',
    bookingLinkNote: 'Partagez ce lien avec vos patients pour qu’ils réservent eux-mêmes. Régénérer le lien invalide immédiatement l’ancien.',
    copyLink: 'Copier le lien', copied: 'Lien copié ✓', regenerateLink: 'Régénérer le lien',
    regenerateLinkConfirm: 'Régénérer invalide immédiatement le lien actuel — les détenteurs de l’ancien lien ne pourront plus réserver. Continuer ?',
    bookingPublic: 'Résa. publique',
    commsSettings: 'Communication et messages',
    commsNote: "Les messages partent uniquement du serveur. Les jetons et clés ne sont jamais réaffichés après l'enregistrement — seuls l'état enregistré et les 4 derniers caractères sont montrés.",
    waEnabled: 'Activer WhatsApp', waPhoneNumberId: 'ID du numéro de téléphone', waAccessToken: "Jeton d'accès",
    waTplConfirmation: 'Modèle de confirmation', waTplReminder: 'Modèle de rappel', waTplDelay: 'Modèle de retard', waTplLang: 'Langue des modèles',
    smsEnabled: 'Activer les SMS', smsApiUrl: "URL de l'API SMS", smsApiKey: "Clé de l'API SMS", smsSenderId: "Nom d'expéditeur SMS",
    secretSaved: 'Enregistré', secretNotSet: 'Non défini', clearSecret: 'Effacer',
    commsSaved: 'Paramètres de communication enregistrés ✓',
    testSendTitle: 'Envoi de test', channelWhatsApp: 'WhatsApp', channelSms: 'SMS',
    testPhone: 'Numéro de test', sendTest: 'Envoyer un test',
    testSent: 'Envoyé avec succès ✓', testFailed: "Échec de l'envoi",
    messages: 'Messages', msgAll: 'Tous', msgTime: 'Heure', msgChannel: 'Canal', msgKind: 'Type',
    msgDetail: 'Détail', msgResend: 'Renvoyer', noMessages: 'Aucun message.',
    msgKindTEST: 'Test', msgKindCONFIRMATION: 'Confirmation', msgKindREMINDER: 'Rappel',
    msgKindDELAY: 'Retard', msgKindMANUAL: 'Manuel',
    msgStatusQUEUED: 'En attente', msgStatusSENT: 'Envoyé', msgStatusFAILED: 'Échec',
    sendConfirm: 'Confirmer', confirmSentOk: 'Confirmation envoyée ✓', confirmSentFailed: "Échec de l'envoi de la confirmation",
    delayNotify: 'Notifier un retard', delayMinutes: 'Retard (minutes)', delaySend: 'Envoyer la notification',
    msgTargeted: 'Ciblés', msgSent: 'Envoyés', msgFailed: 'Échecs', msgSkipped: 'Ignorés',
    cash: 'Caisse', newPayment: 'Nouveau paiement', receiptNo: 'N° de reçu',
    amountDue: 'Montant dû (DA)', amountPaid: 'Montant reçu (DA)',
    freeControle: 'Contrôle gratuit (sans frais)', balance: 'Solde',
    totalDue: 'Total dû (DA)', totalPaid: 'Total reçu (DA)', balanceAfter: 'Solde après (DA)',
    receiptsCount: 'Nombre de reçus', closingStatus: 'État de clôture',
    closed: 'Clôturé', notClosed: 'Non clôturé', closeDay: 'Clôture du jour',
    closeDayNote: 'Comptez les espèces présentes dans la caisse et saisissez le total : la clôture n’est acceptée que si elle correspond exactement au total des reçus du jour ; tout écart est refusé et affiché.',
    countedCash: 'Espèces comptées (DA)', closeTheDay: 'Clôturer le jour', receivedBy: 'Reçu par',
    visitOptional: 'Visite (optionnel)', noVisitOption: '— Sans visite —', issueReceipt: 'Émettre le reçu',
    noPayments: 'Aucun paiement.', payChoosePatient: 'Choisissez d’abord le patient dans les résultats.',
    balanceBefore: 'Solde actuel du patient', balanceAfterPreview: 'Solde après ce paiement',
    dayClosedError: 'Ce jour est clôturé : aucun nouveau paiement.',
    overpaymentError: 'Le montant reçu dépasse le total dû par le patient.',
    freeControleDueError: 'Un contrôle gratuit ne peut pas porter de frais.',
    differenceIs: 'Écart', printReceipt: 'Imprimer le reçu', feeWord: 'tarif', currency: 'DA',
    reports: 'Rapports', reportDay: 'Jour', reportMonth: 'Mois',
    prevPeriod: 'Précédent', nextPeriod: 'Suivant', currentPeriod: 'Période actuelle',
    repVisits: 'Visites de la période', repNewPatients: 'Nouveaux patients',
    repConsultations: 'Consultations', repPrescriptions: 'Ordonnances',
    noShowRate: "Taux d'absence", noShowOf: 'RDV éligibles',
    outstandingNow: 'Solde restant actuel (toutes périodes)',
    statusBreakdown: 'Répartition par statut', daysBreakdown: 'Détail des jours du mois',
    repCount: 'Nombre', repDate: 'Date',
    backups: 'Sauvegardes',
    backupsNote: 'Sauvegarde locale automatique chaque nuit à 23:30 dans le dossier du programme (14 dernières conservées). L’export chiffré avec votre mot de passe est ce qui quitte la clinique — gardez le mot de passe : le perdre, c’est perdre la sauvegarde.',
    backupCount: 'Sauvegardes locales', backupLast: 'Dernière sauvegarde', backupTotalSize: 'Taille totale',
    backupNow: 'Sauvegarder maintenant', backupExport: 'Export chiffré', backupImport: 'Importer / restaurer',
    backupKind: 'Type', backupKindAUTO: 'Automatique', backupKindMANUAL: 'Manuelle',
    backupKindEXPORT: 'Export chiffré', backupKindIMPORT: 'Import',
    backupEncryption: 'Chiffrement', backupEncrypted: 'Chiffrée', backupPlain: 'Non chiffrée',
    backupFile: 'Fichier', noBackups: 'Aucune sauvegarde.',
    backupPruned: 'Supprimée (rotation)', backupNotStored: 'Aucune copie serveur',
    backupCreated: 'Sauvegarde créée.', backupDeleted: 'Sauvegarde supprimée.',
    confirmDeleteBackup: 'Supprimer définitivement cette sauvegarde ?',
    exportWarn: 'La sauvegarde est chiffrée en AES-256 avec le mot de passe de votre choix. Aucune copie n’est conservée sur le serveur et il n’existe aucun moyen de récupérer la sauvegarde si vous oubliez le mot de passe.',
    exportPassword: 'Mot de passe de la sauvegarde (8 caractères min.)', exportPasswordConfirm: 'Confirmer le mot de passe',
    passwordTooShort: 'Mot de passe trop court : 8 caractères minimum.',
    passwordsMismatch: 'Les deux mots de passe ne correspondent pas.',
    exportDone: 'Sauvegarde chiffrée téléchargée.',
    importWarn: 'Attention : la restauration remplace toutes les données actuelles par celles de la sauvegarde importée, après redémarrage du programme. Les données actuelles restent conservées comme copie de sécurité dans le dossier du programme.',
    importFile: 'Fichier de sauvegarde chiffrée (.clinicbak)',
    importConfirm: 'Je comprends que la restauration remplacera les données actuelles après redémarrage',
    importStage: 'Préparer la restauration', importStaged: 'Restauration préparée — redémarrez le programme pour la terminer.',
    importDecryptFailed: 'Déchiffrement impossible : mot de passe incorrect ou fichier corrompu.',
    importInvalid: 'Ce fichier n’est pas une sauvegarde ClinicPro chiffrée valide.',
    importPendingExists: 'Une restauration est déjà préparée — redémarrez ou annulez-la d’abord.',
    restorePendingTitle: 'Restauration en attente de redémarrage',
    restorePendingNote: 'Redémarrez le programme pour terminer la restauration — toutes les données actuelles seront remplacées par celles de la sauvegarde importée, et les données actuelles resteront conservées comme copie de sécurité.',
    cancelRestore: 'Annuler la restauration', restoreCancelled: 'Restauration préparée annulée.',
    backupDownload: 'Télécharger',
    dentalChart: 'Schéma dentaire', dentition: 'Dentition',
    dentitionAdult: 'Adulte', dentitionChild: 'Enfant',
    tooth: 'Dent', toothCondition: 'État', toothNote: 'Note',
    clearTooth: "Effacer l'état", dentalHistory: 'Historique dentaire',
    noDentalHistory: 'Aucun changement.', dentalShowAll: 'Toutes les dents',
    dentalSelectTooth: "Choisissez une dent du schéma pour voir et modifier son état.",
    condHealthy: 'Saine', condCaries: 'Carie', condFilled: 'Obturée', condCrown: 'Couronne',
    condRootCanal: 'Traitement de racine', condImplant: 'Implant', condBridge: 'Bridge',
    condMissing: 'Absente', condExtracted: 'Extraite', condFracture: 'Fracture',
    condOther: 'Autre', condCleared: 'Effacé', condNone: 'Sans état',
    treatmentPlans: 'Plans de traitement', planTitle: 'Titre du plan',
    planTooth: 'Dent concernée (optionnel)', addPlan: 'Ajouter le plan', noPlans: 'Aucun plan de traitement.',
    planActive: 'En cours', planCompleted: 'Terminé', planCancelled: 'Annulé',
    planTotal: 'Total', planBilled: 'Facturé', planCollected: 'Encaissé', planRemaining: 'Restant',
    addStage: "Ajouter une étape", stageTitle: "Titre de l'étape", stagePrice: 'Prix (DA)',
    stageWork: 'État des travaux', stagePay: 'État de paiement',
    stagePlanned: 'Planifiée', stageDone: 'Réalisée', stageBilled: 'Facturée',
    payUnbilled: 'Non facturée', payUnpaid: 'Impayée', payPartial: 'Partielle', payPaid: 'Payée',
    markDone: 'Marquer réalisée', billStage: 'Facturer', completePlan: 'Terminer le plan', cancelPlan: 'Annuler le plan',
    confirmBillStage: 'Facturer cette étape pour', confirmCancelPlan: 'Annuler ce plan ? Les montants facturés restent dus.',
    confirmCompletePlan: 'Terminer ce plan ?', confirmDeleteStage: 'Supprimer cette étape ?',
    planHasUnbilled: 'Impossible de terminer : des étapes ne sont pas facturées.',
    stageNotDoneYet: "Marquez d'abord l'étape comme réalisée avant de la facturer.",
    treatmentStageOptional: 'Étape de traitement (optionnel)', noStageOption: '— Sans étape —',
    lab: 'Laboratoire', labWorks: 'Travaux de laboratoire', newLabWork: 'Nouveau travail de laboratoire', addLabWork: "Enregistrer l'envoi",
    labName: 'Laboratoire', labWorkDesc: 'Travail', labSentDate: 'Envoyé', labExpectedDate: 'Attendu',
    labReceivedDate: 'Reçu', labNotes: 'Notes', noLabWorks: 'Aucun travail de laboratoire.',
    labAtLab: 'Au laboratoire', labOverdueCount: 'En retard', labReceivedToday: "Reçus aujourd'hui",
    labFilterAll: 'Tous', labFilterSent: 'Au laboratoire', labFilterOverdue: 'En retard', labFilterReceived: 'Reçus',
    labStatusSent: 'Au laboratoire', labStatusReceived: 'Reçu', labStatusOverdue: 'En retard',
    receiveLabWork: 'Réceptionner', confirmDeleteLabWork: 'Supprimer ce travail ? (uniquement tant qu\'il est au laboratoire)',
    labInvalidDates: "Dates incohérentes : l'attendu ou la réception précède l'envoi.",
    labLockedMsg: 'Ce travail est reçu : ni modification ni suppression.', labInvalidTooth: 'Numéro de dent invalide.',
    casePhotos: 'Photos du cas', photosBefore: 'Avant', photosAfter: 'Après', addPhoto: 'Ajouter une photo',
    specialtySheets: 'Feuilles de spécialité', newSheet: 'Nouvelle feuille', createSheet: 'Créer la feuille',
    sheetNameAr: 'Nom en arabe', sheetNameFr: 'Nom en français', sheetActive: 'Active',
    sheetCode: 'Code', sheetBuiltin: 'Intégrée', sheetCustom: 'Personnalisée', fieldsCount: 'Nombre de champs',
    selectSheetHint: 'Choisissez une feuille pour modifier ses champs.', sheetFields: 'Champs de la feuille',
    addField: 'Ajouter un champ', editField: 'Modifier le champ', deleteSheet: 'Supprimer la feuille',
    fieldKey: 'Clé du champ', fieldLabelAr: 'Libellé en arabe', fieldLabelFr: 'Libellé en français',
    fieldType: 'Type', fieldUnit: 'Unité', fieldRequired: 'Obligatoire', fieldOptions: 'Options',
    optionValue: 'Valeur', addOption: 'Ajouter une option', noFields: 'Aucun champ pour le moment.',
    ftText: 'Texte', ftNumber: 'Nombre', ftTextarea: 'Texte long', ftSelect: 'Liste de choix',
    ftCheckbox: 'Case à cocher', ftDate: 'Date',
    confirmDeleteSheet: 'Supprimer cette feuille et tous ses champs ?', confirmDeleteField: 'Supprimer ce champ ?',
    sheetErrDuplicateKey: 'Cette clé est déjà utilisée dans cette feuille.', sheetErrInvalidKey: 'Clé invalide : minuscules latines, chiffres et tirets bas, commençant par une lettre.',
    sheetErrOptions: 'Une liste de choix exige au moins une option, à valeur non vide et unique.',
    sheetErrKeyImmutable: 'La clé du champ est fixe et ne peut pas changer.',
    chooseSheet: 'Choisir une feuille…', fillSheetBtn: 'Remplir la feuille',
    yesVal: 'Oui', noVal: 'Non',
    confirmDeleteFilled: 'Supprimer cette feuille remplie de cette consultation ?',
    filledSheetSaved: 'Feuille enregistrée.', noSheetToAdd: 'Toutes les feuilles actives sont déjà remplies pour cette consultation.',
    sheetFillErrRequired: 'Champ obligatoire manquant', sheetFillErrNumber: 'Valeur numérique invalide',
    sheetFillErrDate: 'Date invalide', sheetFillErrOption: 'Option invalide',
    sheetFillErrCheckbox: 'Valeur de case à cocher invalide',
    sheetFillErrAttached: 'Cette feuille est déjà remplie pour cette consultation.',
    sheetFillErrInactive: 'Cette feuille est actuellement désactivée.',
    noPhotos: 'Aucune photo.', doctorOnlyPhoto: 'Chez le médecin', confirmDeletePhoto: 'Supprimer cette photo ?',
    photoInvalidType: 'Images uniquement (JPG ou PNG).', photoInvalidKind: 'Choisissez Avant ou Après.',
    medicalAccess: 'Accès médical', grantAccess: 'Accorder', revokeAccess: 'Révoquer',
    grantedState: 'Accordé', notGrantedState: 'Non accordé', grantedByLabel: 'par',
    grantConfirm: 'Cet utilisateur pourra consulter le contenu des consultations, les feuilles de spécialité remplies et télécharger les pièces jointes. Il ne verra pas les notes secrètes et ne pourra modifier aucun contenu médical. Chaque consultation est journalisée. Continuer ?',
    revokeConfirm: "Révoquer l'accès médical de cet utilisateur ? Effet immédiat.",
    moduleNames: { CORE: 'Noyau', DENTAL: 'Module dentaire', BOOKING_COMMS: 'Réservation & communication', SPECIALTIES: 'Fiches de spécialités' }
  }
};

const state = {
  lang: localStorage.getItem('clinicpro_lang') || 'ar',
  token: localStorage.getItem('clinicpro_token') || null,
  user: null,
  modules: [],
  dentalChart: null,
  dentalSelected: null,
  dentalHistoryFilter: null,
  patientPlans: null,
  planPhotos: {},
  editingPlanId: null,
  editingStageId: null,
  labWorksList: null,
  labFilter: 'ALL',
  labPatientId: null,
  sheetsList: null,
  selectedSheetId: null,
  sheetDefs: null,
  consultSheets: [],
  sheetForm: null,
  editingFieldId: null,
  patientLabWorks: null,
  currentPatient: null,
  editingPatientId: null,
  visitsDate: null,
  apptPatientId: null,
  walkinPatientId: null,
  consultVisitId: null,
  consultPatientId: null,
  consultMeta: null,
  consultPatient: null,
  consultExists: false,
  consultId: null,
  consultReturn: 'visits',
  editingDrugId: null,
  lastHistory: [],
  rxSourceId: null,
  cashDate: null,
  repMode: 'day',
  repDate: null,
  repMonth: null,
  payPatientId: null,
  payBalanceBefore: 0,
  payDefaultFee: null,
  payVisits: []
};

function t(key) { return I18N[state.lang][key] || key; }
function roleLabel(role) {
  return t(role === 'DOCTOR' ? 'roleDoctor' : role === 'RECEPTION' ? 'roleReception' : 'roleAssistant');
}

function applyLang() {
  document.documentElement.lang = state.lang;
  document.documentElement.dir = state.lang === 'ar' ? 'rtl' : 'ltr';
  // Item 9: the <title> was static Arabic even in French mode.
  document.title = 'ClinicPro — ' + t('clinic');
  document.querySelectorAll('[data-i18n]').forEach(el => { el.textContent = t(el.dataset.i18n); });
  document.querySelectorAll('[data-i18n-placeholder]').forEach(el => { el.placeholder = t(el.dataset.i18nPlaceholder); });
  document.querySelectorAll('.lang-toggle').forEach(b => { b.textContent = state.lang === 'ar' ? 'FR' : 'عربي'; });
  localStorage.setItem('clinicpro_lang', state.lang);
}

async function api(path, options = {}) {
  const headers = Object.assign({ 'Content-Type': 'application/json' }, options.headers || {});
  if (state.token) headers['Authorization'] = 'Bearer ' + state.token;
  const res = await fetch(path, Object.assign({}, options, { headers }));
  let body = null;
  try { body = await res.json(); } catch (e) { /* empty body */ }
  return { status: res.status, ok: res.ok, body };
}

function showError(el, msg) { el.textContent = msg; el.classList.remove('hidden'); }
function hideError(el) { el.classList.add('hidden'); }

/* ---------- Boot ---------- */
async function boot() {
  applyLang();
  if (state.token) {
    const me = await api('/api/auth/me');
    if (me.ok) {
      state.user = me.body;
      // Item 9: a returning French user must get French UI on a token boot
      // too — the language was only applied on the login-form path before,
      // so a French session reopened in Arabic until logout + login.
      if (state.user.language && state.user.language !== state.lang) {
        state.lang = state.user.language; applyLang();
      }
      enterApp(); return;
    }
    state.token = null; localStorage.removeItem('clinicpro_token');
  }
  const status = await api('/api/setup/status');
  document.getElementById('auth-view').classList.remove('hidden');
  document.getElementById('app-view').classList.add('hidden');
  const needsSetup = status.ok && status.body.setupRequired;
  document.getElementById('login-form').classList.toggle('hidden', !!needsSetup);
  document.getElementById('setup-form').classList.toggle('hidden', !needsSetup);
}

/* ---------- Auth ---------- */
document.getElementById('login-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('login-error'); hideError(err);
  const res = await api('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify({
      username: document.getElementById('login-username').value.trim(),
      password: document.getElementById('login-password').value
    })
  });
  if (!res.ok) { showError(err, t('loginFailed')); return; }
  state.token = res.body.token; state.user = res.body.user;
  localStorage.setItem('clinicpro_token', state.token);
  if (state.user.language && state.user.language !== state.lang) {
    state.lang = state.user.language; applyLang();
  }
  enterApp();
});

document.getElementById('setup-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('setup-error'); hideError(err);
  const res = await api('/api/setup/first-doctor', {
    method: 'POST',
    body: JSON.stringify({
      fullName: document.getElementById('setup-fullname').value.trim(),
      username: document.getElementById('setup-username').value.trim(),
      password: document.getElementById('setup-password').value,
      language: state.lang
    })
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  document.getElementById('setup-form').classList.add('hidden');
  document.getElementById('login-form').classList.remove('hidden');
  document.getElementById('login-username').value = res.body.username;
  document.getElementById('login-password').focus();
});

document.getElementById('logout-btn').addEventListener('click', async () => {
  await api('/api/auth/logout', { method: 'POST' });
  state.token = null; state.user = null; state.medicalAccess = false;
  localStorage.removeItem('clinicpro_token');
  boot();
});

document.querySelectorAll('.lang-toggle').forEach(b => b.addEventListener('click', () => {
  state.lang = state.lang === 'ar' ? 'fr' : 'ar';
  applyLang();
  if (state.user) renderAll();
}));

/* ---------- Shell ---------- */
/* Explicit medical-access grant (post-plan item): a staff user's OWN grant
   state, fetched fresh at entry — it only shapes the read-only rendering;
   the API re-checks the grant on every request regardless. */
async function refreshMedicalAccess() {
  state.medicalAccess = false;
  if (!state.user || state.user.role === 'DOCTOR') return;
  const res = await api('/api/medical-access/me');
  if (res.ok && res.body) state.medicalAccess = !!res.body.granted;
}

/** May the current user READ medical content? Doctor by role, or granted staff. */
function canMedicalView() {
  return isDoctorUser() || !!state.medicalAccess;
}

async function enterApp() {
  document.getElementById('auth-view').classList.add('hidden');
  document.getElementById('app-view').classList.remove('hidden');
  await refreshMedicalAccess();
  const isDoctor = state.user.role === 'DOCTOR';
  document.querySelectorAll('.doctor-only').forEach(el => el.classList.toggle('hidden', !isDoctor));
  document.querySelectorAll('.doctor-only-action').forEach(el => el.classList.toggle('hidden', !isDoctor));
  document.getElementById('chip-name').textContent = state.user.fullName;
  document.getElementById('chip-role').textContent = roleLabel(state.user.role);
  showView('dashboard');
  renderAll();
}

document.querySelectorAll('.nav-item').forEach(item => {
  item.addEventListener('click', () => showView(item.dataset.nav));
});

const VIEW_TITLES = {
  dashboard: 'dashboard', patients: 'patients', 'patient-detail': 'patients',
  visits: 'visits', drugs: 'drugs', cash: 'cash', reports: 'reports', users: 'users', accesslog: 'accessLog', modules: 'modules',
  backups: 'backups', consultation: 'consultSheet', lab: 'lab', messages: 'messages',
  sheets: 'specialtySheets'
};

function showView(name) {
  const navName = name === 'patient-detail' ? 'patients'
    : name === 'consultation' ? state.consultReturn : name;
  document.querySelectorAll('.nav-item').forEach(n => n.classList.toggle('active', n.dataset.nav === navName));
  document.querySelectorAll('.view').forEach(v => v.classList.add('hidden'));
  document.getElementById('view-' + name).classList.remove('hidden');
  document.getElementById('page-title').textContent = t(VIEW_TITLES[name] || 'dashboard');
  if (name === 'patients') loadPatients();
  if (name === 'visits') loadVisits();
  if (name === 'drugs') loadDrugs();
  if (name === 'cash') loadCash();
  if (name === 'reports') loadReports();
  if (name === 'users') { loadUsers(); loadSettings(); }
  if (name === 'backups') loadBackups();
  if (name === 'accesslog') loadAccessLog();
  if (name === 'modules') renderModules(document.getElementById('modules-list'), true);
  if (name === 'lab') loadLabBoard();
  if (name === 'messages') loadMessageLog();
  if (name === 'sheets') loadSheets();
}

async function renderAll() {
  document.getElementById('stat-user').textContent = state.user.fullName;
  document.getElementById('stat-role').textContent = roleLabel(state.user.role);
  document.getElementById('stat-lang').textContent = state.lang === 'ar' ? 'العربية' : 'Français';
  const res = await api('/api/modules');
  if (res.ok) {
    state.modules = res.body;
    document.getElementById('stat-modules').textContent =
      state.modules.filter(m => m.enabled).length;
    renderModules(document.getElementById('dashboard-modules'), false);
    renderModules(document.getElementById('modules-list'), true);
  }
  const navLab = document.getElementById('nav-lab');
  if (navLab) navLab.classList.toggle('hidden', !dentalModuleOn());
  const navMessages = document.getElementById('nav-messages');
  if (navMessages) navMessages.classList.toggle('hidden', !bookingModuleOn());
  const navSheets = document.getElementById('nav-sheets');
  if (navSheets) navSheets.classList.toggle('hidden',
    !(specialtiesModuleOn() && state.user && state.user.role === 'DOCTOR'));
  if (!document.getElementById('view-sheets').classList.contains('hidden')) loadSheets();
  const delayBtn = document.getElementById('delay-notify-btn');
  if (delayBtn) delayBtn.classList.toggle('hidden', !(bookingModuleOn() && commsCanWrite()));
  if (!document.getElementById('view-lab').classList.contains('hidden')) loadLabBoard();
  if (!document.getElementById('view-messages').classList.contains('hidden')) loadMessageLog();
  if (!document.getElementById('view-patients').classList.contains('hidden')) loadPatients();
  if (!document.getElementById('view-visits').classList.contains('hidden')) loadVisits();
  if (!document.getElementById('view-drugs').classList.contains('hidden')) loadDrugs();
  if (!document.getElementById('view-cash').classList.contains('hidden')) loadCash();
  if (!document.getElementById('view-reports').classList.contains('hidden')) loadReports();
  if (!document.getElementById('view-backups').classList.contains('hidden')) loadBackups();
  if (state.currentPatient && !document.getElementById('view-patient-detail').classList.contains('hidden')) {
    openPatient(state.currentPatient.id, true);
  }
  if (state.consultVisitId && !document.getElementById('view-consultation').classList.contains('hidden')) {
    renderConsultHeader();
  }
}

function renderModules(container, editable) {
  if (!container) return;
  container.innerHTML = '';
  const isDoctor = state.user && state.user.role === 'DOCTOR';
  state.modules.forEach(m => {
    const row = document.createElement('div');
    row.className = 'module-row';
    const name = document.createElement('div');
    name.innerHTML = '<div class="module-name"></div><div class="module-code"></div>';
    name.querySelector('.module-name').textContent = t('moduleNames')[m.moduleCode] || m.moduleCode;
    name.querySelector('.module-code').textContent = m.moduleCode;
    const badge = document.createElement('span');
    badge.className = 'badge ' + (m.enabled ? 'badge-on' : 'badge-off');
    badge.textContent = m.enabled ? t('enabled') : t('disabled');
    row.appendChild(name);
    const spacer = document.createElement('div'); spacer.className = 'spacer'; row.appendChild(spacer);
    row.appendChild(badge);
    if (editable && isDoctor && m.moduleCode !== 'CORE') {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'btn btn-ghost btn-sm';
      btn.textContent = m.enabled ? t('deactivate') : t('activate');
      btn.addEventListener('click', async () => {
        const res = await api('/api/modules/' + m.moduleCode, {
          method: 'PATCH', body: JSON.stringify({ enabled: !m.enabled })
        });
        if (res.ok) renderAll();
      });
      row.appendChild(btn);
    }
    container.appendChild(row);
  });
}

/* ---------- Users ---------- */
async function loadUsers() {
  const res = await api('/api/admin/users');
  const body = document.getElementById('users-body');
  body.innerHTML = '';
  if (!res.ok) return;
  // Explicit medical-access states (doctor-only endpoint, like this screen).
  const grantsRes = await api('/api/admin/medical-access');
  const grantByUser = {};
  if (grantsRes.ok && Array.isArray(grantsRes.body)) {
    grantsRes.body.forEach(g => { grantByUser[g.userId] = g; });
  }
  res.body.forEach(u => {
    const tr = document.createElement('tr');
    const cells = [
      u.fullName, u.username, null, u.language === 'fr' ? 'Français' : 'العربية', null, null, null
    ];
    cells.forEach((val, i) => {
      const td = document.createElement('td');
      if (i === 1) td.innerHTML = '<span class="num"></span>';
      if (i === 1) td.querySelector('.num').textContent = val;
      else if (i === 2) { td.innerHTML = '<span class="badge badge-role"></span>'; td.querySelector('.badge').textContent = roleLabel(u.role); }
      else if (i === 4) { td.innerHTML = '<span class="badge ' + (u.active ? 'badge-on' : 'badge-off') + '"></span>'; td.querySelector('.badge').textContent = u.active ? t('active') : t('inactive'); }
      else if (i === 5) td.appendChild(medicalAccessCell(u, grantByUser[u.id]));
      else if (i === 6) {
        const btn = document.createElement('button');
        btn.type = 'button'; btn.className = 'btn btn-ghost btn-sm';
        btn.textContent = u.active ? t('deactivate') : t('activate');
        btn.addEventListener('click', async () => {
          const r = await api('/api/admin/users/' + u.id, { method: 'PATCH', body: JSON.stringify({ active: !u.active }) });
          if (r.ok) loadUsers();
        });
        td.appendChild(btn);
      }
      else td.textContent = val;
      tr.appendChild(td);
    });
    body.appendChild(tr);
  });
}

/** The «إذن الاطلاع الطبي» cell: state + grant/revoke for staff users (doctors need no grant). */
function medicalAccessCell(user, grant) {
  const wrap = document.createElement('div');
  wrap.className = 'row-actions';
  if (user.role === 'DOCTOR') {
    const dash = document.createElement('span');
    dash.textContent = '—';
    wrap.appendChild(dash);
    return wrap;
  }
  const state = document.createElement('span');
  state.className = 'badge ' + (grant && grant.granted ? 'badge-on' : 'badge-off');
  state.textContent = grant && grant.granted ? t('grantedState') : t('notGrantedState');
  wrap.appendChild(state);
  if (grant && grant.granted) {
    const meta = document.createElement('span');
    meta.className = 'queue-meta';
    meta.textContent = (grant.grantedAt || '').replace('T', ' ').substring(0, 16)
      + ' · ' + t('grantedByLabel') + ' ' + (grant.grantedByName || '');
    wrap.appendChild(meta);
  }
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.className = 'btn ' + (grant && grant.granted ? 'btn-danger-ghost' : 'btn-ghost') + ' btn-sm';
  btn.textContent = grant && grant.granted ? t('revokeAccess') : t('grantAccess');
  btn.addEventListener('click', async () => {
    if (grant && grant.granted) {
      if (!window.confirm(t('revokeConfirm'))) return;
      const r = await api('/api/admin/medical-access/' + user.id + '/revoke', { method: 'POST' });
      if (r.ok) loadUsers();
    } else {
      if (!window.confirm(t('grantConfirm'))) return;
      const r = await api('/api/admin/medical-access/' + user.id + '/grant', { method: 'POST' });
      if (r.ok) loadUsers();
    }
  });
  wrap.appendChild(btn);
  return wrap;
}

const userModal = document.getElementById('user-modal');
document.getElementById('add-user-btn').addEventListener('click', () => userModal.classList.remove('hidden'));
document.getElementById('user-modal-close').addEventListener('click', () => userModal.classList.add('hidden'));
document.getElementById('user-modal-cancel').addEventListener('click', () => userModal.classList.add('hidden'));
document.getElementById('user-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('user-error'); hideError(err);
  const res = await api('/api/admin/users', {
    method: 'POST',
    body: JSON.stringify({
      fullName: document.getElementById('user-fullname').value.trim(),
      username: document.getElementById('user-username').value.trim(),
      password: document.getElementById('user-password').value,
      role: document.getElementById('user-role').value,
      language: document.getElementById('user-language').value
    })
  });
  if (!res.ok) {
    showError(err, res.body && res.body.error === 'USERNAME_TAKEN' ? t('usernameTaken') : t('genericError'));
    return;
  }
  userModal.classList.add('hidden');
  e.target.reset();
  loadUsers();
});

/* ---------- Access log ---------- */
async function loadAccessLog() {
  const res = await api('/api/admin/access-log?limit=100');
  const body = document.getElementById('accesslog-body');
  body.innerHTML = '';
  if (!res.ok) return;
  res.body.forEach(a => {
    const tr = document.createElement('tr');
    const time = document.createElement('td');
    time.innerHTML = '<span class="num"></span>';
    time.querySelector('.num').textContent = (a.createdAt || '').replace('T', ' ').substring(0, 19);
    const user = document.createElement('td'); user.textContent = a.usernameTried || '—';
    const action = document.createElement('td'); action.innerHTML = '<span class="num"></span>'; action.querySelector('.num').textContent = a.action;
    const target = document.createElement('td'); target.textContent = a.target || '—';
    const ip = document.createElement('td'); ip.innerHTML = '<span class="num"></span>'; ip.querySelector('.num').textContent = a.ip || '—';
    const result = document.createElement('td');
    result.innerHTML = '<span class="badge ' + (a.success ? 'badge-on' : 'badge-off') + '">' + (a.success ? '✓' : '✗') + '</span>';
    [time, user, action, target, ip, result].forEach(td => tr.appendChild(td));
    body.appendChild(tr);
  });
}

  /* ---------- Patients ---------- */
function ageOf(birthDate) {
  if (!birthDate) return null;
  const b = new Date(birthDate + 'T00:00:00');
  const now = new Date();
  let age = now.getFullYear() - b.getFullYear();
  const m = now.getMonth() - b.getMonth();
  if (m < 0 || (m === 0 && now.getDate() < b.getDate())) age--;
  return age >= 0 ? age : null;
}

function coverageLabel(code) {
  return code === 'NONE' ? t('coverageNone') : (code || '—');
}

async function loadPatients() {
  const q = document.getElementById('patient-search').value.trim();
  const res = await api('/api/patients' + (q ? '?q=' + encodeURIComponent(q) : ''));
  const body = document.getElementById('patients-body');
  body.innerHTML = '';
  const empty = document.getElementById('patients-empty');
  if (!res.ok || !Array.isArray(res.body)) { empty.classList.remove('hidden'); return; }
  empty.classList.toggle('hidden', res.body.length > 0);
  const isDoctor = state.user && state.user.role === 'DOCTOR';
  res.body.forEach(p => {
    const tr = document.createElement('tr');
    tr.className = 'clickable';
    const fileNo = document.createElement('td');
    fileNo.innerHTML = '<span class="num"></span>';
    fileNo.querySelector('.num').textContent = p.fileNo;
    const name = document.createElement('td');
    name.textContent = p.lastName + ' ' + p.firstName;
    const birth = document.createElement('td');
    birth.innerHTML = '<span class="num"></span>';
    birth.querySelector('.num').textContent = p.birthDate || '—';
    const age = document.createElement('td');
    const a = ageOf(p.birthDate);
    age.textContent = a === null ? '—' : a + ' ' + t('years');
    const phone = document.createElement('td');
    phone.innerHTML = '<span class="num"></span>';
    phone.querySelector('.num').textContent = p.phone || '—';
    const cov = document.createElement('td');
    cov.innerHTML = '<span class="badge ' + (p.coverage && p.coverage !== 'NONE' ? 'badge-bronze' : 'badge-off') + '"></span>';
    cov.querySelector('.badge').textContent = coverageLabel(p.coverage);
    const actions = document.createElement('td');
    const wrap = document.createElement('div');
    wrap.className = 'row-actions';
    const viewBtn = document.createElement('button');
    viewBtn.type = 'button'; viewBtn.className = 'btn btn-ghost btn-sm';
    viewBtn.textContent = t('view');
    viewBtn.addEventListener('click', (e) => { e.stopPropagation(); openPatient(p.id); });
    const editBtn = document.createElement('button');
    editBtn.type = 'button'; editBtn.className = 'btn btn-ghost btn-sm';
    editBtn.textContent = t('edit');
    editBtn.addEventListener('click', (e) => { e.stopPropagation(); openPatientForm(p); });
    wrap.appendChild(viewBtn); wrap.appendChild(editBtn);
    if (isDoctor) {
      const delBtn = document.createElement('button');
      delBtn.type = 'button'; delBtn.className = 'btn btn-danger-ghost btn-sm';
      delBtn.textContent = t('delete');
      delBtn.addEventListener('click', (e) => { e.stopPropagation(); deletePatient(p.id); });
      wrap.appendChild(delBtn);
    }
    actions.appendChild(wrap);
    [fileNo, name, birth, age, phone, cov, actions].forEach(td => tr.appendChild(td));
    tr.addEventListener('click', () => openPatient(p.id));
    body.appendChild(tr);
  });
}

document.getElementById('patient-search-btn').addEventListener('click', loadPatients);
document.getElementById('patient-search').addEventListener('keydown', (e) => {
  if (e.key === 'Enter') { e.preventDefault(); loadPatients(); }
});

function detailItem(container, label, value) {
  const item = document.createElement('div');
  item.className = 'detail-item';
  const l = document.createElement('div'); l.className = 'detail-label'; l.textContent = label;
  const v = document.createElement('div'); v.className = 'detail-value'; v.textContent = value || '—';
  item.appendChild(l); item.appendChild(v);
  container.appendChild(item);
}

async function openPatient(id, keepView) {
  const res = await api('/api/patients/' + id);
  if (!res.ok) return;
  const p = res.body;
  state.currentPatient = p;
  document.getElementById('patient-detail-title').textContent =
    t('fileNo') + ' ' + p.fileNo + ' — ' + p.lastName + ' ' + p.firstName;
  const personal = document.getElementById('patient-detail-personal');
  personal.innerHTML = '';
  detailItem(personal, t('lastName'), p.lastName);
  detailItem(personal, t('firstName'), p.firstName);
  detailItem(personal, t('birthDate'), p.birthDate);
  const a = ageOf(p.birthDate);
  detailItem(personal, t('age'), a === null ? null : a + ' ' + t('years'));
  detailItem(personal, t('sex'), p.sex === 'M' ? t('male') : p.sex === 'F' ? t('female') : null);
  detailItem(personal, t('phone'), p.phone);
  detailItem(personal, t('phone2'), p.phone2);
  detailItem(personal, t('wilaya'), p.wilaya);
  detailItem(personal, t('commune'), p.commune);
  detailItem(personal, t('address'), p.address);
  detailItem(personal, t('bloodGroup'), p.bloodGroup);
  const coverage = document.getElementById('patient-detail-coverage');
  coverage.innerHTML = '';
  detailItem(coverage, t('coverage'), coverageLabel(p.coverage));
  detailItem(coverage, t('coverageNo'), p.coverageNo);
  const medical = document.getElementById('patient-detail-medical');
  medical.innerHTML = '';
  detailItem(medical, t('allergies'), p.allergies);
  detailItem(medical, t('chronicNotes'), p.chronicNotes);
  // Secret notes: the block exists only when the API returned the field (doctor DTO).
  const secretBlock = document.getElementById('patient-secret-block');
  if (Object.prototype.hasOwnProperty.call(p, 'secretNotes')) {
    secretBlock.classList.remove('hidden');
    const secret = document.getElementById('patient-detail-secret');
    secret.innerHTML = '';
    detailItem(secret, t('secretNotes'), p.secretNotes);
  } else {
    secretBlock.classList.add('hidden');
  }
  document.getElementById('patient-delete-btn').classList.toggle('hidden',
    !(state.user && state.user.role === 'DOCTOR'));
  loadPatientBalance(p.id);
  loadPatientHistory(p.id);
  loadAttachments(p.id);
  loadPatientPrescriptions(p.id);
  loadDentalChart(p.id);
  loadTreatmentPlans(p.id);
  loadPatientLabWorks(p.id);
  if (!keepView) showView('patient-detail');
  else {
    // language toggle while on detail: re-apply static labels only
    document.querySelectorAll('#view-patient-detail [data-i18n]').forEach(el => { el.textContent = t(el.dataset.i18n); });
  }
}

document.getElementById('patient-back-btn').addEventListener('click', () => showView('patients'));
document.getElementById('patient-edit-btn').addEventListener('click', () => {
  if (state.currentPatient) openPatientForm(state.currentPatient);
});
document.getElementById('patient-delete-btn').addEventListener('click', () => {
  if (state.currentPatient) deletePatient(state.currentPatient.id, true);
});

async function deletePatient(id, goBackToList) {
  if (!window.confirm(t('confirmDeletePatient'))) return;
  const res = await api('/api/patients/' + id, { method: 'DELETE' });
  if (!res.ok) return;
  state.currentPatient = null;
  if (goBackToList) showView('patients'); else loadPatients();
}

/* ----- Dental chart (Phase 2, Item D1) -----
   Rendered inside the patient detail ONLY when the DENTAL module licence is
   enabled and the user is the doctor; both rules are enforced server-side
   (ModuleGuard + DOCTOR-only controller) — this gating is cosmetic. */
const TOOTH_CONDITIONS = ['HEALTHY', 'CARIES', 'FILLED', 'CROWN', 'ROOT_CANAL',
  'IMPLANT', 'BRIDGE', 'MISSING', 'EXTRACTED', 'FRACTURE', 'OTHER'];
const CONDITION_I18N = {
  HEALTHY: 'condHealthy', CARIES: 'condCaries', FILLED: 'condFilled', CROWN: 'condCrown',
  ROOT_CANAL: 'condRootCanal', IMPLANT: 'condImplant', BRIDGE: 'condBridge',
  MISSING: 'condMissing', EXTRACTED: 'condExtracted', FRACTURE: 'condFracture', OTHER: 'condOther'
};
const FDI_LAYOUT = {
  ADULT: {
    upper: [[18, 17, 16, 15, 14, 13, 12, 11], [21, 22, 23, 24, 25, 26, 27, 28]],
    lower: [[48, 47, 46, 45, 44, 43, 42, 41], [31, 32, 33, 34, 35, 36, 37, 38]]
  },
  CHILD: {
    upper: [[55, 54, 53, 52, 51], [61, 62, 63, 64, 65]],
    lower: [[85, 84, 83, 82, 81], [71, 72, 73, 74, 75]]
  }
};

function dentalModuleOn() {
  return state.modules.some(m => m.moduleCode === 'DENTAL' && m.enabled);
}

async function loadDentalChart(patientId) {
  const block = document.getElementById('patient-dental-block');
  block.classList.add('hidden');
  state.dentalChart = null;
  state.dentalSelected = null;
  state.dentalHistoryFilter = null;
  if (!(state.user && state.user.role === 'DOCTOR')) return;
  if (!state.modules.length) {
    const mods = await api('/api/modules');
    if (mods.ok) state.modules = mods.body;
  }
  if (!dentalModuleOn()) return;
  const res = await api('/api/dental/patients/' + patientId + '/chart');
  if (!res.ok) return;
  state.dentalChart = {
    patientId,
    dentition: res.body.dentition,
    states: new Map(res.body.states.map(s => [s.toothFdi, s]))
  };
  block.classList.remove('hidden');
  renderDentalChart();
  renderDentalEditor();
  loadDentalHistory(patientId);
}

function renderDentalChart() {
  const chart = state.dentalChart;
  if (!chart) return;
  const adultBtn = document.getElementById('dental-dent-adult');
  const childBtn = document.getElementById('dental-dent-child');
  adultBtn.className = 'btn btn-sm ' + (chart.dentition === 'ADULT' ? 'btn-primary' : 'btn-ghost');
  childBtn.className = 'btn btn-sm ' + (chart.dentition === 'CHILD' ? 'btn-primary' : 'btn-ghost');
  const wrap = document.getElementById('dental-chart');
  wrap.innerHTML = '';
  const layout = FDI_LAYOUT[chart.dentition];
  ['upper', 'lower'].forEach(arch => {
    const row = document.createElement('div');
    row.className = 'dental-arch';
    layout[arch].forEach((half, hi) => {
      if (hi === 1) {
        const mid = document.createElement('div');
        mid.className = 'dental-midline';
        row.appendChild(mid);
      }
      half.forEach(fdi => row.appendChild(toothButton(fdi)));
    });
    wrap.appendChild(row);
  });
  const legend = document.getElementById('dental-legend');
  legend.innerHTML = '';
  TOOTH_CONDITIONS.forEach(c => {
    const item = document.createElement('span');
    item.className = 'dental-legend-item';
    const sw = document.createElement('span');
    sw.className = 'dental-swatch tooth-' + c;
    const lb = document.createElement('span');
    lb.textContent = t(CONDITION_I18N[c]);
    item.appendChild(sw);
    item.appendChild(lb);
    legend.appendChild(item);
  });
}

function toothButton(fdi) {
  const st = state.dentalChart.states.get(fdi);
  const b = document.createElement('button');
  b.type = 'button';
  b.className = 'tooth-btn' + (st ? ' tooth-' + st.condition : '')
    + (state.dentalSelected === fdi ? ' selected' : '');
  b.textContent = fdi;
  b.title = st ? t(CONDITION_I18N[st.condition]) : t('condNone');
  b.addEventListener('click', () => selectTooth(fdi));
  return b;
}

function selectTooth(fdi) {
  state.dentalSelected = fdi;
  state.dentalHistoryFilter = fdi;
  renderDentalChart();
  renderDentalEditor();
  loadDentalHistory(state.dentalChart.patientId);
}

function renderDentalEditor() {
  const hint = document.getElementById('dental-editor-hint');
  const form = document.getElementById('dental-editor-form');
  const fdi = state.dentalSelected;
  if (!fdi || !state.dentalChart) {
    hint.classList.remove('hidden');
    form.classList.add('hidden');
    return;
  }
  hint.classList.add('hidden');
  form.classList.remove('hidden');
  document.getElementById('dental-tooth-no').textContent = fdi;
  const st = state.dentalChart.states.get(fdi);
  document.getElementById('dental-tooth-current').textContent =
    st ? t(CONDITION_I18N[st.condition]) : t('condNone');
  const select = document.getElementById('dental-cond-select');
  select.innerHTML = '';
  TOOTH_CONDITIONS.forEach(c => {
    const opt = document.createElement('option');
    opt.value = c;
    opt.textContent = t(CONDITION_I18N[c]);
    select.appendChild(opt);
  });
  select.value = st ? st.condition : 'HEALTHY';
  document.getElementById('dental-note-input').value = st ? (st.note || '') : '';
  document.getElementById('dental-clear-btn').disabled = !st;
  document.getElementById('dental-editor-msg').textContent = '';
}

async function saveToothState() {
  const chart = state.dentalChart;
  const fdi = state.dentalSelected;
  if (!chart || !fdi) return;
  const res = await api('/api/dental/patients/' + chart.patientId + '/teeth/' + fdi, {
    method: 'PUT',
    body: JSON.stringify({
      condition: document.getElementById('dental-cond-select').value,
      note: document.getElementById('dental-note-input').value || null
    })
  });
  const msg = document.getElementById('dental-editor-msg');
  if (!res.ok) { msg.textContent = t('genericError'); return; }
  msg.textContent = '✓ ' + t('savedOk');
  await refreshDental(chart.patientId);
}

async function clearToothState() {
  const chart = state.dentalChart;
  const fdi = state.dentalSelected;
  if (!chart || !fdi) return;
  if (!window.confirm(t('clearTooth') + ' — ' + fdi + ' ?')) return;
  const res = await api('/api/dental/patients/' + chart.patientId + '/teeth/' + fdi, { method: 'DELETE' });
  if (!res.ok) {
    document.getElementById('dental-editor-msg').textContent = t('genericError');
    return;
  }
  await refreshDental(chart.patientId);
}

async function refreshDental(patientId) {
  const selected = state.dentalSelected;
  const res = await api('/api/dental/patients/' + patientId + '/chart');
  if (!res.ok) return;
  state.dentalChart = {
    patientId,
    dentition: res.body.dentition,
    states: new Map(res.body.states.map(s => [s.toothFdi, s]))
  };
  state.dentalSelected = selected;
  renderDentalChart();
  renderDentalEditor();
  loadDentalHistory(patientId);
}

async function setDentition(dentition) {
  const chart = state.dentalChart;
  if (!chart || chart.dentition === dentition) return;
  const res = await api('/api/dental/patients/' + chart.patientId + '/profile', {
    method: 'PUT',
    body: JSON.stringify({ dentition })
  });
  if (!res.ok) return;
  state.dentalSelected = null;
  state.dentalHistoryFilter = null;
  await refreshDental(chart.patientId);
}

async function loadDentalHistory(patientId) {
  const box = document.getElementById('dental-history');
  const empty = document.getElementById('dental-history-empty');
  const allBtn = document.getElementById('dental-history-all');
  box.innerHTML = '';
  const filter = state.dentalHistoryFilter;
  allBtn.classList.toggle('hidden', !filter);
  const path = '/api/dental/patients/' + patientId + '/history' + (filter ? '?tooth=' + filter : '');
  const res = await api(path);
  if (!res.ok || !Array.isArray(res.body)) { empty.classList.remove('hidden'); return; }
  empty.classList.toggle('hidden', res.body.length > 0);
  res.body.forEach(h => box.appendChild(dentalHistoryRow(h)));
}

function condLabel(condition) {
  if (condition === null || condition === undefined) return t('condNone');
  return t(CONDITION_I18N[condition]);
}

function dentalHistoryRow(h) {
  const row = document.createElement('div');
  row.className = 'dental-history-row';
  const tooth = document.createElement('span');
  tooth.className = 'dental-history-tooth';
  tooth.textContent = h.toothFdi;
  tooth.dir = 'ltr';
  const change = document.createElement('span');
  change.className = 'dental-history-change';
  const newLabel = h.newCondition === null ? t('condCleared') : condLabel(h.newCondition);
  const arrow = state.lang === 'fr' ? ' → ' : ' ← ';
  change.textContent = condLabel(h.oldCondition) + arrow + newLabel;
  row.appendChild(tooth);
  row.appendChild(change);
  if (h.note) {
    const note = document.createElement('span');
    note.className = 'dental-history-note';
    note.textContent = h.note;
    row.appendChild(note);
  }
  const meta = document.createElement('span');
  meta.className = 'dental-history-meta';
  meta.textContent = (h.changedByName || '') + ' · '
    + (h.createdAt || '').replace('T', ' ').substring(0, 16);
  row.appendChild(meta);
  return row;
}

document.getElementById('dental-dent-adult').addEventListener('click', () => setDentition('ADULT'));
document.getElementById('dental-dent-child').addEventListener('click', () => setDentition('CHILD'));
document.getElementById('dental-save-btn').addEventListener('click', saveToothState);
document.getElementById('dental-clear-btn').addEventListener('click', clearToothState);

/* ----- Treatment plans (Phase 2, Item D2) -----
   Inside the patient detail, only when the DENTAL module licence is enabled.
   The doctor manages plans; reception sees the same section read-only. Both
   rules (and the module gate) are enforced server-side — this is cosmetic.
   Money shown here is DERIVED by the API from stages + payments. */
const PLAN_STATUS_I18N = { ACTIVE: 'planActive', COMPLETED: 'planCompleted', CANCELLED: 'planCancelled' };
const STAGE_STATUS_I18N = { PLANNED: 'stagePlanned', DONE: 'stageDone', BILLED: 'stageBilled' };
const STAGE_PAY_I18N = { UNBILLED: 'payUnbilled', UNPAID: 'payUnpaid', PARTIAL: 'payPartial', PAID: 'payPaid' };

function isDoctorUser() {
  return !!(state.user && state.user.role === 'DOCTOR');
}

async function loadTreatmentPlans(patientId) {
  const block = document.getElementById('patient-plans-block');
  block.classList.add('hidden');
  state.patientPlans = null;
  state.editingPlanId = null;
  state.editingStageId = null;
  hideError(document.getElementById('plans-msg'));
  if (!(state.user && (state.user.role === 'DOCTOR' || state.user.role === 'RECEPTION'))) return;
  if (!state.modules.length) {
    const mods = await api('/api/modules');
    if (mods.ok) state.modules = mods.body;
  }
  if (!dentalModuleOn()) return;
  const res = await api('/api/dental/patients/' + patientId + '/plans');
  if (!res.ok) return;
  state.patientPlans = res.body;
  // Item D4: each plan's photo metadata rides along (bytes stay doctor-only).
  state.planPhotos = {};
  await Promise.all(state.patientPlans.map(async plan => {
    const pr = await api('/api/dental/plans/' + plan.id + '/photos');
    state.planPhotos[plan.id] = pr.ok && Array.isArray(pr.body) ? pr.body : [];
  }));
  block.classList.remove('hidden');
  document.getElementById('plan-create-form').classList.toggle('hidden', !isDoctorUser());
  renderPlans();
}

function planError(res) {
  const msg = document.getElementById('plans-msg');
  const code = res.body && res.body.error;
  showError(msg, code === 'PLAN_HAS_UNBILLED_STAGES' ? t('planHasUnbilled')
    : code === 'STAGE_NOT_DONE' ? t('stageNotDoneYet')
    : code === 'DAY_CLOSED' ? t('dayClosedError')
    : t('genericError'));
}

async function refreshPlans() {
  if (state.currentPatient) await loadTreatmentPlans(state.currentPatient.id);
}

function badge(text, cls) {
  const b = document.createElement('span');
  b.className = 'badge ' + cls;
  b.textContent = text;
  return b;
}

function planStatusBadge(status) {
  return badge(t(PLAN_STATUS_I18N[status]),
    status === 'ACTIVE' ? 'badge-info' : status === 'COMPLETED' ? 'badge-on' : 'badge-off');
}

function smallBtn(label, cls, onClick) {
  const b = document.createElement('button');
  b.type = 'button';
  b.className = 'btn btn-sm ' + cls;
  b.textContent = label;
  b.addEventListener('click', onClick);
  return b;
}

function renderPlans() {
  const list = document.getElementById('plans-list');
  const empty = document.getElementById('plans-empty');
  revokePlanPhotoUrls();
  list.innerHTML = '';
  const plans = state.patientPlans || [];
  empty.classList.toggle('hidden', plans.length > 0);
  plans.forEach(plan => list.appendChild(planCard(plan)));
}

function planCard(plan) {
  const doctor = isDoctorUser();
  const active = plan.status === 'ACTIVE';
  const card = document.createElement('div');
  card.className = 'plan-card';

  const head = document.createElement('div');
  head.className = 'plan-head';
  const title = document.createElement('span');
  title.className = 'plan-title';
  title.textContent = plan.title;
  head.appendChild(title);
  if (plan.toothFdi != null) {
    head.appendChild(badge(t('tooth') + ' ' + plan.toothFdi, 'badge-bronze'));
  }
  head.appendChild(planStatusBadge(plan.status));
  if (doctor && active) {
    const actions = document.createElement('span');
    actions.className = 'plan-actions';
    actions.appendChild(smallBtn(t('edit'), 'btn-ghost', () => {
      state.editingPlanId = state.editingPlanId === plan.id ? null : plan.id;
      renderPlans();
    }));
    actions.appendChild(smallBtn(t('completePlan'), 'btn-ghost', () => completePlan(plan)));
    actions.appendChild(smallBtn(t('cancelPlan'), 'btn-danger-ghost', () => cancelPlan(plan)));
    head.appendChild(actions);
  }
  card.appendChild(head);

  if (doctor && state.editingPlanId === plan.id) {
    card.appendChild(planEditForm(plan));
  }

  const totals = document.createElement('div');
  totals.className = 'plan-totals';
  totals.textContent = t('planTotal') + ' : ' + money(plan.totalPrice)
    + ' · ' + t('planBilled') + ' : ' + money(plan.billedTotal)
    + ' · ' + t('planCollected') + ' : ' + money(plan.collectedTotal)
    + ' · ' + t('planRemaining') + ' : ' + money(plan.remainingOnPlan);
  card.appendChild(totals);

  const wrap = document.createElement('div');
  wrap.className = 'table-wrap';
  const table = document.createElement('table');
  table.className = 'table';
  const thead = document.createElement('thead');
  const htr = document.createElement('tr');
  ['#', t('stageTitle'), t('stagePrice'), t('stageWork'), t('stagePay'), t('planCollected')]
    .forEach(h => { const th = document.createElement('th'); th.textContent = h; htr.appendChild(th); });
  if (doctor) { const th = document.createElement('th'); th.textContent = t('actions'); htr.appendChild(th); }
  thead.appendChild(htr);
  table.appendChild(thead);
  const tbody = document.createElement('tbody');
  (plan.stages || []).forEach(stage => {
    tbody.appendChild(state.editingStageId === stage.id
      ? stageEditRow(plan, stage) : stageRow(plan, stage, doctor, active));
  });
  table.appendChild(tbody);
  wrap.appendChild(table);
  card.appendChild(wrap);

  if (doctor && active) {
    card.appendChild(stageAddForm(plan));
  }
  card.appendChild(planPhotosBlock(plan));
  return card;
}

/* ----- Case photos (Phase 2, Item D4) -----
   Before/after photos of a plan, inside its card. Metadata is listed for
   every role, but the image BYTES are doctor-only server-side: the doctor's
   thumbnails are fetched with the JWT as blob URLs (the print-logo pattern),
   while other roles get a clean placeholder tile (name + «لدى الطبيب»)
   instead of a broken image. Upload is open to every role (chairside). */
let planPhotoBlobUrls = [];

function revokePlanPhotoUrls() {
  planPhotoBlobUrls.forEach(u => URL.revokeObjectURL(u));
  planPhotoBlobUrls = [];
}

function planPhotosBlock(plan) {
  const wrap = document.createElement('div');
  wrap.className = 'plan-photos';
  const title = document.createElement('div');
  title.className = 'plan-photos-title';
  title.textContent = t('casePhotos');
  wrap.appendChild(title);
  const cols = document.createElement('div');
  cols.className = 'plan-photos-cols';
  cols.appendChild(photoColumn(plan, 'BEFORE'));
  cols.appendChild(photoColumn(plan, 'AFTER'));
  wrap.appendChild(cols);
  return wrap;
}

function photoColumn(plan, kind) {
  const col = document.createElement('div');
  col.className = 'photo-col';
  const head = document.createElement('div');
  head.className = 'photo-col-head';
  head.textContent = t(kind === 'BEFORE' ? 'photosBefore' : 'photosAfter');
  col.appendChild(head);
  const photos = (state.planPhotos[plan.id] || []).filter(p => p.kind === kind);
  const grid = document.createElement('div');
  grid.className = 'photo-grid';
  if (!photos.length) {
    const none = document.createElement('span');
    none.className = 'card-note';
    none.textContent = t('noPhotos');
    grid.appendChild(none);
  }
  photos.forEach(photo => grid.appendChild(photoTile(plan, photo)));
  col.appendChild(grid);
  const label = document.createElement('label');
  label.className = 'btn btn-ghost btn-sm photo-upload-btn';
  label.textContent = t('addPhoto');
  const input = document.createElement('input');
  input.type = 'file';
  input.accept = 'image/*';
  input.classList.add('hidden');
  input.addEventListener('change', async () => {
    const file = input.files && input.files[0];
    input.value = '';
    if (file) await uploadPlanPhoto(plan, kind, file);
  });
  label.appendChild(input);
  col.appendChild(label);
  return col;
}

function photoTile(plan, photo) {
  const tile = document.createElement('div');
  tile.className = 'photo-tile';
  if (isDoctorUser()) {
    const img = document.createElement('img');
    img.alt = photo.fileName;
    img.title = photo.fileName;
    tile.appendChild(img);
    fetch('/api/dental/plans/' + plan.id + '/photos/' + photo.id + '/download', {
      headers: { 'Authorization': 'Bearer ' + state.token }
    }).then(r => (r.ok ? r.blob() : null)).then(blob => {
      if (!blob) return;
      const url = URL.createObjectURL(blob);
      planPhotoBlobUrls.push(url);
      img.src = url;
      img.addEventListener('click', () => openPhotoLightbox(url));
    }).catch(() => { /* a missing file leaves the empty tile, never a crash */ });
    tile.appendChild(smallBtn(t('delete'), 'btn-danger-ghost photo-del', async () => {
      if (!confirm(t('confirmDeletePhoto'))) return;
      const res = await api('/api/dental/plans/' + plan.id + '/photos/' + photo.id, { method: 'DELETE' });
      if (!res.ok) { planError(res); return; }
      await refreshPlanPhotos(plan.id);
    }));
  } else {
    const ph = document.createElement('div');
    ph.className = 'photo-placeholder';
    const name = document.createElement('span');
    name.className = 'photo-ph-name';
    name.textContent = photo.fileName;
    const note = document.createElement('span');
    note.className = 'photo-ph-note';
    note.textContent = t('doctorOnlyPhoto');
    ph.appendChild(name);
    ph.appendChild(note);
    tile.appendChild(ph);
  }
  return tile;
}

function openPhotoLightbox(url) {
  const overlay = document.createElement('div');
  overlay.className = 'photo-lightbox';
  const img = document.createElement('img');
  img.src = url;
  overlay.appendChild(img);
  overlay.addEventListener('click', () => overlay.remove());
  document.body.appendChild(overlay);
}

async function refreshPlanPhotos(planId) {
  const pr = await api('/api/dental/plans/' + planId + '/photos');
  if (pr.ok && Array.isArray(pr.body)) state.planPhotos[planId] = pr.body;
  renderPlans();
}

async function uploadPlanPhoto(plan, kind, file) {
  const form = new FormData();
  form.append('file', file);
  form.append('kind', kind);
  const res = await fetch('/api/dental/plans/' + plan.id + '/photos', {
    method: 'POST',
    headers: { 'Authorization': 'Bearer ' + state.token },
    body: form
  });
  if (!res.ok) {
    let code = null;
    try { code = (await res.json()).error; } catch (e) { /* not json */ }
    const msg = document.getElementById('plans-msg');
    showError(msg, code === 'INVALID_TYPE' ? t('photoInvalidType')
      : code === 'INVALID_PHOTO_KIND' ? t('photoInvalidKind') : t('genericError'));
    return;
  }
  hideError(document.getElementById('plans-msg'));
  await refreshPlanPhotos(plan.id);
}

function numCell(val) {
  const td = document.createElement('td');
  const span = document.createElement('span');
  span.className = 'num';
  span.textContent = val;
  td.appendChild(span);
  return td;
}

function stageRow(plan, stage, doctor, planActive) {
  const tr = document.createElement('tr');
  tr.appendChild(numCell(stage.seq));
  const titleTd = document.createElement('td');
  titleTd.textContent = stage.title;
  tr.appendChild(titleTd);
  tr.appendChild(numCell(stage.priceDzd));
  const workTd = document.createElement('td');
  workTd.appendChild(badge(t(STAGE_STATUS_I18N[stage.status]),
    stage.status === 'BILLED' ? 'badge-on' : stage.status === 'DONE' ? 'badge-info' : 'badge-muted'));
  tr.appendChild(workTd);
  const payTd = document.createElement('td');
  payTd.appendChild(badge(t(STAGE_PAY_I18N[stage.paymentState]),
    stage.paymentState === 'PAID' ? 'badge-on' : stage.paymentState === 'PARTIAL' ? 'badge-bronze'
      : stage.paymentState === 'UNPAID' ? 'badge-off' : 'badge-muted'));
  tr.appendChild(payTd);
  tr.appendChild(numCell(stage.collectedDzd));
  if (doctor) {
    const act = document.createElement('td');
    if (planActive) {
      if (stage.status === 'PLANNED') {
        act.appendChild(smallBtn(t('markDone'), 'btn-ghost', () => planStageAction(stage, 'done')));
        act.appendChild(smallBtn(t('edit'), 'btn-ghost', () => {
          state.editingStageId = stage.id;
          renderPlans();
        }));
        act.appendChild(smallBtn(t('delete'), 'btn-danger-ghost', () => deleteStage(stage)));
      } else if (stage.status === 'DONE') {
        act.appendChild(smallBtn(t('billStage'), 'btn-primary', () => billStage(stage)));
        act.appendChild(smallBtn(t('edit'), 'btn-ghost', () => {
          state.editingStageId = stage.id;
          renderPlans();
        }));
      }
    }
    tr.appendChild(act);
  }
  return tr;
}

function stageEditRow(plan, stage) {
  const tr = document.createElement('tr');
  tr.appendChild(numCell(stage.seq));
  const titleTd = document.createElement('td');
  const titleInput = document.createElement('input');
  titleInput.className = 'input';
  titleInput.type = 'text';
  titleInput.maxLength = 255;
  titleInput.value = stage.title;
  titleTd.appendChild(titleInput);
  tr.appendChild(titleTd);
  const priceTd = document.createElement('td');
  const priceInput = document.createElement('input');
  priceInput.className = 'input';
  priceInput.type = 'number';
  priceInput.min = '0';
  priceInput.step = '1';
  priceInput.dir = 'ltr';
  priceInput.value = stage.priceDzd;
  priceTd.appendChild(priceInput);
  tr.appendChild(priceTd);
  tr.appendChild(document.createElement('td'));
  tr.appendChild(document.createElement('td'));
  tr.appendChild(document.createElement('td'));
  const act = document.createElement('td');
  act.appendChild(smallBtn(t('save'), 'btn-primary', async () => {
    const price = parseInt(priceInput.value, 10);
    if (!titleInput.value.trim() || isNaN(price) || price < 0) { planError({ body: {} }); return; }
    const res = await api('/api/dental/stages/' + stage.id, {
      method: 'PUT',
      body: JSON.stringify({ title: titleInput.value.trim(), priceDzd: price })
    });
    if (!res.ok) { planError(res); return; }
    state.editingStageId = null;
    await refreshPlans();
  }));
  act.appendChild(smallBtn(t('cancel'), 'btn-ghost', () => {
    state.editingStageId = null;
    renderPlans();
  }));
  tr.appendChild(act);
  return tr;
}

function stageAddForm(plan) {
  const form = document.createElement('form');
  form.className = 'stage-add-form';
  const titleInput = document.createElement('input');
  titleInput.className = 'input';
  titleInput.type = 'text';
  titleInput.maxLength = 255;
  titleInput.required = true;
  titleInput.placeholder = t('stageTitle');
  const priceInput = document.createElement('input');
  priceInput.className = 'input';
  priceInput.type = 'number';
  priceInput.min = '0';
  priceInput.step = '1';
  priceInput.required = true;
  priceInput.dir = 'ltr';
  priceInput.placeholder = t('stagePrice');
  const btn = document.createElement('button');
  btn.type = 'submit';
  btn.className = 'btn btn-ghost btn-sm';
  btn.textContent = t('addStage');
  form.appendChild(titleInput);
  form.appendChild(priceInput);
  form.appendChild(btn);
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const price = parseInt(priceInput.value, 10);
    if (!titleInput.value.trim() || isNaN(price) || price < 0) { planError({ body: {} }); return; }
    const res = await api('/api/dental/plans/' + plan.id + '/stages', {
      method: 'POST',
      body: JSON.stringify({ title: titleInput.value.trim(), priceDzd: price })
    });
    if (!res.ok) { planError(res); return; }
    await refreshPlans();
  });
  return form;
}

function planEditForm(plan) {
  const form = document.createElement('form');
  form.className = 'plan-edit-form';
  const titleInput = document.createElement('input');
  titleInput.className = 'input';
  titleInput.type = 'text';
  titleInput.maxLength = 255;
  titleInput.required = true;
  titleInput.value = plan.title;
  const toothInput = document.createElement('input');
  toothInput.className = 'input';
  toothInput.type = 'number';
  toothInput.min = '11';
  toothInput.max = '85';
  toothInput.step = '1';
  toothInput.dir = 'ltr';
  toothInput.placeholder = t('planTooth');
  if (plan.toothFdi != null) toothInput.value = plan.toothFdi;
  const btn = document.createElement('button');
  btn.type = 'submit';
  btn.className = 'btn btn-primary btn-sm';
  btn.textContent = t('save');
  form.appendChild(titleInput);
  form.appendChild(toothInput);
  form.appendChild(btn);
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const tooth = toothInput.value ? parseInt(toothInput.value, 10) : null;
    const res = await api('/api/dental/plans/' + plan.id, {
      method: 'PUT',
      body: JSON.stringify({ title: titleInput.value.trim(), toothFdi: tooth })
    });
    if (!res.ok) { planError(res); return; }
    state.editingPlanId = null;
    await refreshPlans();
  });
  return form;
}

async function planStageAction(stage, action) {
  hideError(document.getElementById('plans-msg'));
  const res = await api('/api/dental/stages/' + stage.id + '/' + action, { method: 'POST' });
  if (!res.ok) { planError(res); return; }
  await refreshPlans();
}

async function billStage(stage) {
  hideError(document.getElementById('plans-msg'));
  const question = t('confirmBillStage') + ' ' + money(stage.priceDzd)
    + (state.lang === 'fr' ? ' ?' : '؟');
  if (!window.confirm(question)) return;
  const res = await api('/api/dental/stages/' + stage.id + '/bill', { method: 'POST' });
  if (!res.ok) { planError(res); return; }
  await refreshPlans();
  if (state.currentPatient) loadPatientBalance(state.currentPatient.id);
}

async function deleteStage(stage) {
  if (!window.confirm(t('confirmDeleteStage'))) return;
  hideError(document.getElementById('plans-msg'));
  const res = await api('/api/dental/stages/' + stage.id, { method: 'DELETE' });
  if (!res.ok) { planError(res); return; }
  await refreshPlans();
}

async function completePlan(plan) {
  if (!window.confirm(t('confirmCompletePlan'))) return;
  hideError(document.getElementById('plans-msg'));
  const res = await api('/api/dental/plans/' + plan.id + '/complete', { method: 'POST' });
  if (!res.ok) { planError(res); return; }
  await refreshPlans();
}

async function cancelPlan(plan) {
  if (!window.confirm(t('confirmCancelPlan'))) return;
  hideError(document.getElementById('plans-msg'));
  const res = await api('/api/dental/plans/' + plan.id + '/cancel', { method: 'POST' });
  if (!res.ok) { planError(res); return; }
  await refreshPlans();
}

document.getElementById('plan-create-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  hideError(document.getElementById('plans-msg'));
  if (!state.currentPatient) return;
  const title = document.getElementById('plan-title-input').value.trim();
  const toothVal = document.getElementById('plan-tooth-input').value;
  const tooth = toothVal ? parseInt(toothVal, 10) : null;
  if (!title) return;
  const res = await api('/api/dental/patients/' + state.currentPatient.id + '/plans', {
    method: 'POST',
    body: JSON.stringify({ title, toothFdi: tooth })
  });
  const msg = document.getElementById('plan-create-msg');
  if (!res.ok) { msg.textContent = t('genericError'); planError(res); return; }
  msg.textContent = '';
  document.getElementById('plan-title-input').value = '';
  document.getElementById('plan-tooth-input').value = '';
  await refreshPlans();
});
document.getElementById('dental-history-all').addEventListener('click', () => {
  state.dentalHistoryFilter = null;
  if (state.dentalChart) loadDentalHistory(state.dentalChart.patientId);
});

/* ----- Patient form (create / edit) ----- */
const patientModal = document.getElementById('patient-modal');

function openPatientForm(patient) {
  const isDoctor = state.user && state.user.role === 'DOCTOR';
  state.editingPatientId = patient ? patient.id : null;
  document.getElementById('patient-modal-title').textContent = patient ? t('editPatient') : t('newPatient');
  document.getElementById('pf-secret-field').classList.toggle('hidden', !isDoctor);
  hideError(document.getElementById('patient-error'));
  const set = (id, v) => { document.getElementById(id).value = v || ''; };
  set('pf-lastname', patient && patient.lastName);
  set('pf-firstname', patient && patient.firstName);
  set('pf-birthdate', patient && patient.birthDate);
  document.getElementById('pf-sex').value = patient && patient.sex ? patient.sex : 'M';
  set('pf-phone', patient && patient.phone);
  set('pf-phone2', patient && patient.phone2);
  set('pf-wilaya', patient && patient.wilaya);
  set('pf-commune', patient && patient.commune);
  set('pf-address', patient && patient.address);
  document.getElementById('pf-coverage').value = patient && patient.coverage ? patient.coverage : 'NONE';
  set('pf-coverageno', patient && patient.coverageNo);
  set('pf-bloodgroup', patient && patient.bloodGroup);
  set('pf-allergies', patient && patient.allergies);
  set('pf-chronic', patient && patient.chronicNotes);
  set('pf-secret', patient && patient.secretNotes);
  patientModal.classList.remove('hidden');
}

document.getElementById('add-patient-btn').addEventListener('click', () => openPatientForm(null));
document.getElementById('patient-modal-close').addEventListener('click', () => patientModal.classList.add('hidden'));
document.getElementById('patient-modal-cancel').addEventListener('click', () => patientModal.classList.add('hidden'));

document.getElementById('patient-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('patient-error'); hideError(err);
  const val = (id) => document.getElementById(id).value.trim();
  const payload = {
    lastName: val('pf-lastname'),
    firstName: val('pf-firstname'),
    birthDate: val('pf-birthdate') || null,
    sex: document.getElementById('pf-sex').value,
    phone: val('pf-phone'),
    phone2: val('pf-phone2') || null,
    wilaya: val('pf-wilaya') || null,
    commune: val('pf-commune') || null,
    address: val('pf-address') || null,
    coverage: document.getElementById('pf-coverage').value,
    coverageNo: val('pf-coverageno') || null,
    bloodGroup: val('pf-bloodgroup') || null,
    allergies: val('pf-allergies') || null,
    chronicNotes: val('pf-chronic') || null,
    secretNotes: val('pf-secret') || null
  };
  const editing = state.editingPatientId;
  const res = await api(editing ? '/api/patients/' + editing : '/api/patients', {
    method: editing ? 'PUT' : 'POST',
    body: JSON.stringify(payload)
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  patientModal.classList.add('hidden');
  e.target.reset();
  if (editing && state.currentPatient && state.currentPatient.id === editing) {
    openPatient(editing, false);
  } else {
    showView('patients');
  }
});


/* ---------- Visits: agenda + waiting queue, ONE flow ---------- */
function isoDate(d) {
  const pad = (n) => String(n).padStart(2, '0');
  return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate());
}
function visitsDay() {
  if (!state.visitsDate) state.visitsDate = isoDate(new Date());
  return state.visitsDate;
}
function shortTime(v) { return v ? String(v).substring(0, 5) : '—'; }

const STATUS_BADGES = {
  BOOKED: 'badge-booked', WAITING: 'badge-info', IN_CONSULT: 'badge-bronze',
  DONE: 'badge-on', NO_SHOW: 'badge-off', CANCELLED: 'badge-muted'
};
function statusBadge(status) {
  const span = document.createElement('span');
  span.className = 'badge ' + (STATUS_BADGES[status] || 'badge-muted');
  span.textContent = t('status' + status.charAt(0) + status.slice(1).toLowerCase().replace(/_([a-z])/g, (m, c) => c.toUpperCase()));
  return span;
}

/** Item C1: «حجز عمومي» marker on visits booked through the public page. */
function sourceBadge(v) {
  if (!v || v.bookingSource !== 'PUBLIC') return null;
  const span = document.createElement('span');
  span.className = 'badge badge-bronze';
  span.textContent = t('bookingPublic');
  return span;
}

function visitActionButton(label, className, onClick) {
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.className = 'btn ' + className + ' btn-sm';
  btn.textContent = label;
  btn.addEventListener('click', onClick);
  return btn;
}

async function visitPost(path) {
  const res = await api(path, { method: 'POST' });
  if (res.ok) loadVisits();
  return res;
}
async function visitSetStatus(id, status) {
  const res = await api('/api/visits/' + id + '/status', {
    method: 'POST', body: JSON.stringify({ status })
  });
  if (res.ok) loadVisits();
  return res;
}

/** Action buttons valid for a visit's current state (doctor-only acts hidden for other roles — the API enforces regardless). */
function visitActions(v) {
  const wrap = document.createElement('div');
  wrap.className = 'row-actions';
  const isDoctor = state.user && state.user.role === 'DOCTOR';
  if (v.status === 'BOOKED') {
    wrap.appendChild(visitActionButton(t('checkIn'), 'btn-primary', () => visitPost('/api/visits/' + v.id + '/check-in')));
    // Item C3: manual booking confirmation (module-gated, doctor + reception — the API enforces it)
    if (bookingModuleOn() && commsCanWrite()) {
      wrap.appendChild(visitActionButton(t('sendConfirm'), 'btn-ghost', () => sendVisitConfirmation(v.id)));
    }
    wrap.appendChild(visitActionButton(t('markNoShow'), 'btn-ghost', () => visitSetStatus(v.id, 'NO_SHOW')));
    wrap.appendChild(visitActionButton(t('cancelVisit'), 'btn-danger-ghost', () => visitSetStatus(v.id, 'CANCELLED')));
  } else if (v.status === 'WAITING') {
    if (isDoctor) wrap.appendChild(visitActionButton(t('startConsult'), 'btn-primary', () => visitSetStatus(v.id, 'IN_CONSULT')));
    wrap.appendChild(visitActionButton(t('markNoShow'), 'btn-ghost', () => visitSetStatus(v.id, 'NO_SHOW')));
    wrap.appendChild(visitActionButton(t('cancelVisit'), 'btn-danger-ghost', () => visitSetStatus(v.id, 'CANCELLED')));
  } else if (v.status === 'IN_CONSULT' && isDoctor) {
    wrap.appendChild(visitActionButton(t('openSheet'), 'btn-ghost',
      () => openConsultation(v.id, v.patientId, v, 'visits')));
    wrap.appendChild(visitActionButton(t('finishVisit'), 'btn-primary', () => visitSetStatus(v.id, 'DONE')));
  } else if (v.status === 'IN_CONSULT' && canMedicalView()) {
    // Granted staff: open the sheet READ-ONLY (finishing stays the doctor's act).
    wrap.appendChild(visitActionButton(t('openSheet'), 'btn-ghost',
      () => openConsultation(v.id, v.patientId, v, 'visits')));
  }
  return wrap;
}

async function loadVisits() {
  const day = visitsDay();
  const dateInput = document.getElementById('visits-date');
  if (dateInput.value !== day) dateInput.value = day;
  const res = await api('/api/visits?date=' + encodeURIComponent(day));
  const queueBox = document.getElementById('queue-now');
  const bookedBody = document.getElementById('booked-body');
  const finishedBody = document.getElementById('finished-body');
  queueBox.innerHTML = ''; bookedBody.innerHTML = ''; finishedBody.innerHTML = '';
  if (!res.ok || !Array.isArray(res.body)) return;
  const visits = res.body;
  const inFlow = visits.filter(v => v.status === 'IN_CONSULT' || v.status === 'WAITING')
    .sort((a, b) => {
      if (a.status !== b.status) return a.status === 'IN_CONSULT' ? -1 : 1;
      return (a.queueNo || 0) - (b.queueNo || 0);
    });
  const booked = visits.filter(v => v.status === 'BOOKED');
  const finished = visits.filter(v => v.status === 'DONE' || v.status === 'NO_SHOW' || v.status === 'CANCELLED');

  document.getElementById('queue-now-empty').classList.toggle('hidden', inFlow.length > 0);
  document.getElementById('booked-empty').classList.toggle('hidden', booked.length > 0);
  document.getElementById('finished-empty').classList.toggle('hidden', finished.length > 0);

  // Group A — the waiting room now: IN_CONSULT highlighted first, then WAITING by queue number
  inFlow.forEach(v => {
    const row = document.createElement('div');
    row.className = 'queue-row' + (v.status === 'IN_CONSULT' ? ' queue-row-active' : '');
    const qno = document.createElement('div');
    qno.className = 'queue-no';
    qno.textContent = v.queueNo != null ? v.queueNo : '—';
    const main = document.createElement('div');
    main.className = 'queue-main';
    const name = document.createElement('div');
    name.className = 'queue-name';
    name.textContent = v.patientName;
    const meta = document.createElement('div');
    meta.className = 'queue-meta';
    const parts = [
      t('fileNo') + ' ' + v.fileNo,
      v.phone || '',
      t('arrivalTime') + ' ' + shortTime(v.arrivalTime),
      t(v.type === 'WALK_IN' ? 'typeWalkIn' : 'typeAppointment'),
      v.reason || ''
    ].filter(Boolean);
    meta.textContent = parts.join(' · ');
    main.appendChild(name); main.appendChild(meta);
    row.appendChild(qno); row.appendChild(main);
    row.appendChild(statusBadge(v.status));
    const srcBadge = sourceBadge(v);
    if (srcBadge) row.appendChild(srcBadge);
    row.appendChild(visitActions(v));
    queueBox.appendChild(row);
  });

  // Group B — today's booked appointments, by scheduled time (API order)
  booked.forEach(v => {
    const tr = document.createElement('tr');
    const cells = [shortTime(v.appointmentTime), v.fileNo, v.patientName, v.phone || '—', v.reason || '—'];
    cells.forEach((val, i) => {
      const td = document.createElement('td');
      if (i === 0 || i === 1 || i === 3) { td.innerHTML = '<span class="num"></span>'; td.querySelector('.num').textContent = val; }
      else td.textContent = val;
      tr.appendChild(td);
    });
    const st = document.createElement('td'); st.appendChild(statusBadge(v.status));
    const bookedSrc = sourceBadge(v);
    if (bookedSrc) st.appendChild(bookedSrc);
    tr.appendChild(st);
    const act = document.createElement('td'); act.appendChild(visitActions(v)); tr.appendChild(act);
    bookedBody.appendChild(tr);
  });

  // Finished — muted rows at the bottom
  finished.forEach(v => {
    const tr = document.createElement('tr');
    tr.className = 'row-finished';
    const cells = [v.queueNo != null ? v.queueNo : '—', v.fileNo, v.patientName, v.phone || '—'];
    cells.forEach(val => {
      const td = document.createElement('td');
      td.innerHTML = '<span class="num"></span>';
      td.querySelector('.num').textContent = val;
      tr.appendChild(td);
    });
    const st = document.createElement('td'); st.appendChild(statusBadge(v.status));
    const finSrc = sourceBadge(v);
    if (finSrc) st.appendChild(finSrc);
    tr.appendChild(st);
    const act = document.createElement('td');
    if (v.status === 'DONE' && state.user && state.user.role === 'DOCTOR') {
      act.appendChild(visitActionButton(t('openSheet'), 'btn-ghost',
        () => openConsultation(v.id, v.patientId, v, 'visits')));
    }
    tr.appendChild(act);
    finishedBody.appendChild(tr);
  });
}

function shiftVisitsDay(delta) {
  const d = new Date(visitsDay() + 'T00:00:00');
  d.setDate(d.getDate() + delta);
  state.visitsDate = isoDate(d);
  loadVisits();
}
document.getElementById('visits-prev-day').addEventListener('click', () => shiftVisitsDay(-1));
document.getElementById('visits-next-day').addEventListener('click', () => shiftVisitsDay(1));
document.getElementById('visits-today').addEventListener('click', () => { state.visitsDate = isoDate(new Date()); loadVisits(); });
document.getElementById('visits-refresh').addEventListener('click', loadVisits);
document.getElementById('visits-date').addEventListener('change', (e) => {
  if (e.target.value) { state.visitsDate = e.target.value; loadVisits(); }
});

/* ----- Messaging triggers + log (Phase 3, Item C3) -----
   Confirmations, the delay blast and the resend all ride the C2 send
   path through the server-side fallback chain. Everything here is
   cosmetic gating (module flag + role); the /api/comms endpoints
   enforce both. The log screen reads GET /api/comms/log. */
function commsCanWrite() {
  return !!(state.user && (state.user.role === 'DOCTOR' || state.user.role === 'RECEPTION'));
}

function visitsMsg(text) {
  const el = document.getElementById('visits-msg');
  el.textContent = text;
  el.classList.toggle('hidden', !text);
}

async function sendVisitConfirmation(visitId) {
  const res = await api('/api/comms/visits/' + visitId + '/confirm', { method: 'POST' });
  if (!res.ok) { visitsMsg(t('confirmSentFailed')); return; }
  const sent = Array.isArray(res.body) && res.body.some(r => r.status === 'SENT');
  visitsMsg(sent ? t('confirmSentOk') : t('confirmSentFailed'));
}

/* Delay notice dialog */
function openDelayModal() {
  document.getElementById('delay-result').classList.add('hidden');
  document.getElementById('delay-error').classList.add('hidden');
  document.getElementById('delay-modal').classList.remove('hidden');
}
function closeDelayModal() {
  document.getElementById('delay-modal').classList.add('hidden');
}
document.getElementById('delay-notify-btn').addEventListener('click', openDelayModal);
document.getElementById('delay-modal-close').addEventListener('click', closeDelayModal);
document.getElementById('delay-modal-cancel').addEventListener('click', closeDelayModal);
document.getElementById('delay-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const minutes = Number(document.getElementById('delay-minutes').value);
  const result = document.getElementById('delay-result');
  const err = document.getElementById('delay-error');
  result.classList.add('hidden');
  err.classList.add('hidden');
  const res = await api('/api/comms/delay', { method: 'POST', body: JSON.stringify({ minutes }) });
  if (!res.ok) {
    err.textContent = t('genericError');
    err.classList.remove('hidden');
    return;
  }
  const c = res.body;
  result.textContent = t('msgTargeted') + ': ' + c.targeted + ' · ' + t('msgSent') + ': ' + c.sent
    + ' · ' + t('msgFailed') + ': ' + c.failed + ' · ' + t('msgSkipped') + ': ' + c.skipped;
  result.classList.remove('hidden');
});

/* Message log screen */
const MSG_STATUS_BADGES = { SENT: 'badge-on', FAILED: 'badge-off', QUEUED: 'badge-info' };
function msgStatusBadge(status) {
  const span = document.createElement('span');
  span.className = 'badge ' + (MSG_STATUS_BADGES[status] || 'badge-muted');
  span.textContent = t('msgStatus' + status);
  return span;
}

async function loadMessageLog() {
  const params = new URLSearchParams();
  const status = document.getElementById('messages-filter-status').value;
  const channel = document.getElementById('messages-filter-channel').value;
  const kind = document.getElementById('messages-filter-kind').value;
  if (status) params.set('status', status);
  if (channel) params.set('channel', channel);
  if (kind) params.set('kind', kind);
  params.set('limit', '100');
  const res = await api('/api/comms/log?' + params.toString());
  const body = document.getElementById('messages-body');
  body.innerHTML = '';
  const msg = document.getElementById('messages-msg');
  msg.classList.add('hidden');
  if (!res.ok || !Array.isArray(res.body)) {
    document.getElementById('messages-empty').classList.remove('hidden');
    return;
  }
  document.getElementById('messages-empty').classList.toggle('hidden', res.body.length > 0);
  res.body.forEach(m => {
    const tr = document.createElement('tr');
    const time = document.createElement('td');
    time.innerHTML = '<span class="num"></span>';
    time.querySelector('.num').textContent = m.createdAt ? String(m.createdAt).replace('T', ' ').substring(0, 16) : '—';
    tr.appendChild(time);
    const patient = document.createElement('td');
    patient.textContent = m.patientName || '—';
    tr.appendChild(patient);
    const phone = document.createElement('td');
    phone.innerHTML = '<span class="num"></span>';
    phone.querySelector('.num').textContent = m.recipientPhone || '—';
    tr.appendChild(phone);
    const chan = document.createElement('td');
    chan.textContent = t(m.channel === 'WHATSAPP' ? 'channelWhatsApp' : 'channelSms');
    tr.appendChild(chan);
    const kindTd = document.createElement('td');
    kindTd.textContent = t('msgKind' + m.kind);
    tr.appendChild(kindTd);
    const st = document.createElement('td');
    st.appendChild(msgStatusBadge(m.status));
    tr.appendChild(st);
    const detail = document.createElement('td');
    detail.textContent = m.providerMessageId || m.errorSummary || '—';
    tr.appendChild(detail);
    const act = document.createElement('td');
    if (m.status === 'FAILED' && commsCanWrite()) {
      act.appendChild(visitActionButton(t('msgResend'), 'btn-ghost', async () => {
        const r = await api('/api/comms/log/' + m.id + '/resend', { method: 'POST' });
        if (!r.ok) {
          msg.textContent = t('genericError');
          msg.classList.remove('hidden');
          return;
        }
        loadMessageLog();
      }));
    }
    tr.appendChild(act);
    body.appendChild(tr);
  });
}
document.getElementById('messages-refresh').addEventListener('click', loadMessageLog);
['messages-filter-status', 'messages-filter-channel', 'messages-filter-kind'].forEach(id =>
  document.getElementById(id).addEventListener('change', loadMessageLog));

/* ----- Dental lab works (Phase 2, Item D3) -----
   Follow-up board across patients + a mini-section in the patient detail.
   Rendered only when the DENTAL module licence is enabled; the status
   (SENT / RECEIVED / OVERDUE) is DERIVED server-side. Reads are open to all
   roles (logistics), sends/receives are doctor+reception, delete is
   doctor-only — the API enforces all of it; this gating is cosmetic. */
function labCanWrite() {
  return !!(state.user && (state.user.role === 'DOCTOR' || state.user.role === 'RECEPTION'));
}

function labStatusBadge(work) {
  if (work.status === 'RECEIVED') return badge(t('labStatusReceived'), 'badge-on');
  if (work.overdue) return badge(t('labStatusOverdue'), 'badge-off');
  return badge(t('labStatusSent'), 'badge-bronze');
}

function labError(res) {
  const code = res.body && res.body.error;
  return code === 'INVALID_DATES' ? t('labInvalidDates')
    : code === 'LAB_LOCKED' ? t('labLockedMsg')
    : code === 'INVALID_TOOTH' ? t('labInvalidTooth')
    : t('genericError');
}

function textCell(val) {
  const td = document.createElement('td');
  td.textContent = val == null || val === '' ? '—' : val;
  return td;
}

/** One lab-work row; the board shows the patient column, the patient section does not. */
function labWorkRow(work, showPatient, onChanged) {
  const tr = document.createElement('tr');
  if (work.overdue) tr.className = 'row-overdue';
  if (showPatient) tr.appendChild(textCell(work.patientName));
  tr.appendChild(textCell(work.workDescription));
  tr.appendChild(numCell(work.toothFdi == null ? '—' : work.toothFdi));
  tr.appendChild(textCell(work.labName));
  tr.appendChild(textCell(work.sentDate));
  tr.appendChild(textCell(work.expectedDate));
  const statusTd = document.createElement('td');
  statusTd.appendChild(labStatusBadge(work));
  if (work.status === 'RECEIVED' && work.receivedDate) {
    const sub = document.createElement('div');
    sub.className = 'queue-meta';
    sub.textContent = t('labReceivedDate') + ' : ' + work.receivedDate;
    statusTd.appendChild(sub);
  }
  tr.appendChild(statusTd);
  const act = document.createElement('td');
  if (work.status === 'SENT') {
    if (labCanWrite()) {
      act.appendChild(smallBtn(t('receiveLabWork'), 'btn-primary', async () => {
        const res = await api('/api/dental/lab-works/' + work.id + '/receive', {
          method: 'POST', body: JSON.stringify({})
        });
        if (!res.ok) { window.alert(labError(res)); return; }
        onChanged();
      }));
    }
    if (isDoctorUser()) {
      act.appendChild(smallBtn(t('delete'), 'btn-danger-ghost', async () => {
        if (!window.confirm(t('confirmDeleteLabWork'))) return;
        const res = await api('/api/dental/lab-works/' + work.id, { method: 'DELETE' });
        if (!res.ok) { window.alert(labError(res)); return; }
        onChanged();
      }));
    }
  }
  tr.appendChild(act);
  return tr;
}

async function loadLabBoard() {
  hideError(document.getElementById('lab-msg'));
  if (!state.modules.length) {
    const mods = await api('/api/modules');
    if (mods.ok) state.modules = mods.body;
  }
  document.getElementById('nav-lab').classList.toggle('hidden', !dentalModuleOn());
  state.labWorksList = [];
  if (dentalModuleOn()) {
    const res = await api('/api/dental/lab-works');
    if (res.ok && Array.isArray(res.body)) state.labWorksList = res.body;
  }
  document.getElementById('lab-create-card').classList.toggle('hidden', !labCanWrite());
  const sentInput = document.getElementById('lab-sent-input');
  if (!sentInput.value) sentInput.value = isoDate(new Date());
  renderLabBoard();
}

function labSummaryChip(label, count, extraCls) {
  const chip = document.createElement('span');
  chip.className = 'lab-chip' + (extraCls ? ' ' + extraCls : '');
  const strong = document.createElement('strong');
  strong.textContent = count;
  chip.appendChild(strong);
  chip.appendChild(document.createTextNode(label));
  return chip;
}

function renderLabBoard() {
  const works = state.labWorksList || [];
  const today = isoDate(new Date());
  const summary = document.getElementById('lab-summary');
  summary.innerHTML = '';
  summary.appendChild(labSummaryChip(t('labAtLab'), works.filter(w => w.status === 'SENT').length));
  summary.appendChild(labSummaryChip(t('labOverdueCount'),
    works.filter(w => w.overdue).length, works.some(w => w.overdue) ? 'lab-chip-overdue' : ''));
  summary.appendChild(labSummaryChip(t('labReceivedToday'),
    works.filter(w => w.receivedDate === today).length));
  document.querySelectorAll('.lab-filter-btn').forEach(btn => {
    btn.classList.toggle('active', btn.dataset.labFilter === state.labFilter);
  });
  const filtered = works.filter(w => state.labFilter === 'ALL' ? true
    : state.labFilter === 'OVERDUE' ? w.overdue
    : w.status === state.labFilter);
  const body = document.getElementById('lab-body');
  body.innerHTML = '';
  filtered.forEach(w => body.appendChild(labWorkRow(w, true, loadLabBoard)));
  document.getElementById('lab-empty').classList.toggle('hidden', filtered.length > 0);
}

document.querySelectorAll('.lab-filter-btn').forEach(btn => {
  btn.addEventListener('click', () => { state.labFilter = btn.dataset.labFilter; renderLabBoard(); });
});
document.getElementById('lab-refresh').addEventListener('click', loadLabBoard);

const labPicker = wirePatientPicker('lab', (id) => { state.labPatientId = id; });

document.getElementById('lab-create-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('lab-create-error');
  hideError(err);
  document.getElementById('lab-create-msg').textContent = '';
  if (!state.labPatientId) { showError(err, t('choosePatient')); return; }
  const toothVal = document.getElementById('lab-tooth-input').value;
  const res = await api('/api/dental/lab-works', {
    method: 'POST',
    body: JSON.stringify({
      patientId: state.labPatientId,
      labName: document.getElementById('lab-name-input').value.trim(),
      workDescription: document.getElementById('lab-desc-input').value.trim(),
      toothFdi: toothVal ? parseInt(toothVal, 10) : null,
      sentDate: document.getElementById('lab-sent-input').value || null,
      expectedDate: document.getElementById('lab-expected-input').value || null,
      notes: document.getElementById('lab-notes-input').value.trim() || null
    })
  });
  if (!res.ok) { showError(err, labError(res)); return; }
  labPicker.reset();
  document.getElementById('lab-name-input').value = '';
  document.getElementById('lab-desc-input').value = '';
  document.getElementById('lab-tooth-input').value = '';
  document.getElementById('lab-notes-input').value = '';
  document.getElementById('lab-expected-input').value = '';
  document.getElementById('lab-sent-input').value = isoDate(new Date());
  document.getElementById('lab-create-msg').textContent = t('savedOk');
  loadLabBoard();
});

/* ----- Patient lab works mini-section (patient detail) ----- */
async function loadPatientLabWorks(patientId) {
  const block = document.getElementById('patient-lab-block');
  block.classList.add('hidden');
  state.patientLabWorks = null;
  hideError(document.getElementById('patient-lab-msg'));
  if (!state.modules.length) {
    const mods = await api('/api/modules');
    if (mods.ok) state.modules = mods.body;
  }
  if (!dentalModuleOn()) return;
  const res = await api('/api/dental/patients/' + patientId + '/lab-works');
  if (!res.ok) return;
  state.patientLabWorks = res.body;
  block.classList.remove('hidden');
  document.getElementById('patient-lab-form').classList.toggle('hidden', !labCanWrite());
  document.getElementById('pl-lab-sent').value = isoDate(new Date());
  renderPatientLabWorks();
}

function renderPatientLabWorks() {
  const works = state.patientLabWorks || [];
  const body = document.getElementById('patient-lab-body');
  body.innerHTML = '';
  works.forEach(w => body.appendChild(labWorkRow(w, false,
    () => { if (state.currentPatient) loadPatientLabWorks(state.currentPatient.id); })));
  document.getElementById('patient-lab-empty').classList.toggle('hidden', works.length > 0);
}

document.getElementById('patient-lab-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const msg = document.getElementById('patient-lab-msg');
  hideError(msg);
  document.getElementById('patient-lab-form-msg').textContent = '';
  if (!state.currentPatient) return;
  const toothVal = document.getElementById('pl-lab-tooth').value;
  const res = await api('/api/dental/lab-works', {
    method: 'POST',
    body: JSON.stringify({
      patientId: state.currentPatient.id,
      labName: document.getElementById('pl-lab-name').value.trim(),
      workDescription: document.getElementById('pl-lab-desc').value.trim(),
      toothFdi: toothVal ? parseInt(toothVal, 10) : null,
      sentDate: document.getElementById('pl-lab-sent').value || null,
      expectedDate: document.getElementById('pl-lab-expected').value || null
    })
  });
  if (!res.ok) { showError(msg, labError(res)); return; }
  document.getElementById('pl-lab-name').value = '';
  document.getElementById('pl-lab-desc').value = '';
  document.getElementById('pl-lab-tooth').value = '';
  document.getElementById('pl-lab-expected').value = '';
  document.getElementById('patient-lab-form-msg').textContent = t('savedOk');
  loadPatientLabWorks(state.currentPatient.id);
});

/* ----- Patient picker (search-select) shared by the two visit modals ----- */
function wirePatientPicker(prefix, setSelected) {
  const input = document.getElementById(prefix + '-patient-search');
  const box = document.getElementById(prefix + '-picker');
  const chosen = document.getElementById(prefix + '-patient-chosen');
  let timer = null;
  input.addEventListener('input', () => {
    setSelected(null);
    chosen.classList.add('hidden');
    clearTimeout(timer);
    const q = input.value.trim();
    if (!q) { box.classList.add('hidden'); box.innerHTML = ''; return; }
    timer = setTimeout(async () => {
      const res = await api('/api/patients?q=' + encodeURIComponent(q));
      box.innerHTML = '';
      if (!res.ok || !Array.isArray(res.body) || res.body.length === 0) { box.classList.add('hidden'); return; }
      res.body.slice(0, 8).forEach(p => {
        const item = document.createElement('button');
        item.type = 'button';
        item.className = 'picker-item';
        const label = document.createElement('span');
        label.textContent = p.lastName + ' ' + p.firstName;
        const meta = document.createElement('span');
        meta.className = 'num';
        meta.textContent = t('fileNo') + ' ' + p.fileNo + ' · ' + (p.phone || '');
        item.appendChild(label); item.appendChild(meta);
        item.addEventListener('click', () => {
          setSelected(p.id);
          input.value = p.lastName + ' ' + p.firstName;
          box.classList.add('hidden');
          chosen.textContent = t('fileNo') + ' ' + p.fileNo + ' — ' + p.lastName + ' ' + p.firstName + ' · ' + (p.phone || '');
          chosen.classList.remove('hidden');
        });
        box.appendChild(item);
      });
      box.classList.remove('hidden');
    }, 250);
  });
  return {
    reset() {
      input.value = ''; box.innerHTML = ''; box.classList.add('hidden');
      chosen.classList.add('hidden'); setSelected(null);
    }
  };
}
const apptPicker = wirePatientPicker('appt', (id) => { state.apptPatientId = id; });
const walkinPicker = wirePatientPicker('walkin', (id) => { state.walkinPatientId = id; });

/* ----- Book appointment modal ----- */
const apptModal = document.getElementById('appt-modal');
document.getElementById('book-appt-btn').addEventListener('click', () => {
  apptPicker.reset();
  document.getElementById('appt-date').value = visitsDay();
  document.getElementById('appt-time').value = '';
  document.getElementById('appt-reason').value = '';
  hideError(document.getElementById('appt-error'));
  apptModal.classList.remove('hidden');
});
document.getElementById('appt-modal-close').addEventListener('click', () => apptModal.classList.add('hidden'));
document.getElementById('appt-modal-cancel').addEventListener('click', () => apptModal.classList.add('hidden'));
document.getElementById('appt-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('appt-error'); hideError(err);
  if (!state.apptPatientId) { showError(err, t('choosePatient')); return; }
  const res = await api('/api/visits', {
    method: 'POST',
    body: JSON.stringify({
      patientId: state.apptPatientId,
      date: document.getElementById('appt-date').value,
      time: document.getElementById('appt-time').value || null,
      reason: document.getElementById('appt-reason').value.trim() || null
    })
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  state.visitsDate = document.getElementById('appt-date').value || visitsDay();
  apptModal.classList.add('hidden');
  loadVisits();
});

/* ----- Walk-in modal ----- */
const walkinModal = document.getElementById('walkin-modal');
document.getElementById('walkin-btn').addEventListener('click', () => {
  walkinPicker.reset();
  document.getElementById('walkin-reason').value = '';
  hideError(document.getElementById('walkin-error'));
  walkinModal.classList.remove('hidden');
});
document.getElementById('walkin-modal-close').addEventListener('click', () => walkinModal.classList.add('hidden'));
document.getElementById('walkin-modal-cancel').addEventListener('click', () => walkinModal.classList.add('hidden'));
document.getElementById('walkin-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('walkin-error'); hideError(err);
  if (!state.walkinPatientId) { showError(err, t('choosePatient')); return; }
  const res = await api('/api/visits/walk-in', {
    method: 'POST',
    body: JSON.stringify({
      patientId: state.walkinPatientId,
      reason: document.getElementById('walkin-reason').value.trim() || null
    })
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  state.visitsDate = isoDate(new Date()); // a walk-in always joins TODAY's queue
  walkinModal.classList.add('hidden');
  loadVisits();
});

/* ---------- Item 4: patient visit history + attachments ---------- */
async function loadPatientHistory(patientId) {
  const box = document.getElementById('patient-history');
  const empty = document.getElementById('patient-history-empty');
  box.innerHTML = '';
  const res = await api('/api/patients/' + patientId + '/visits');
  if (!res.ok || !Array.isArray(res.body)) { empty.classList.remove('hidden'); state.lastHistory = []; return; }
  state.lastHistory = res.body;
  empty.classList.toggle('hidden', res.body.length > 0);
  // Granted staff render the same READ view as the doctor (diagnosis line,
  // sheet view, filled-sheet blocks) — the API serves it only under a grant.
  const canMedical = canMedicalView();
  res.body.forEach(row => {
    const item = document.createElement('div');
    item.className = 'history-row';
    const date = document.createElement('span');
    date.innerHTML = '<span class="num"></span>';
    date.querySelector('.num').textContent = row.visitDate || '—';
    const reason = document.createElement('span');
    reason.className = 'history-reason';
    reason.textContent = row.reason || '—';
    item.appendChild(date);
    item.appendChild(statusBadge(row.status));
    item.appendChild(reason);
    if (row.hasConsultation) {
      const mark = document.createElement('span');
      mark.className = 'badge badge-bronze';
      mark.textContent = t('hasSheet');
      item.appendChild(mark);
    }
    if (canMedical && Object.prototype.hasOwnProperty.call(row, 'diagnosis') && row.diagnosis) {
      const diag = document.createElement('span');
      diag.className = 'history-diagnosis';
      diag.textContent = t('diagnosis') + ' : ' + row.diagnosis;
      item.appendChild(diag);
    }
    if (canMedical && (row.status === 'IN_CONSULT' || row.status === 'DONE')) {
      item.appendChild(visitActionButton(t('openSheet'), 'btn-ghost',
        () => openConsultation(row.visitId, patientId, row, 'patient-detail')));
    }
    box.appendChild(item);
    // Filled specialty sheets (Item S2) render under the history rows of
    // whoever may read them (doctor, or granted staff). The fetch is
    // grant-checked + module-gated at the API; any refusal (module off,
    // no grant) is swallowed — the section simply never appears.
    if (canMedical && row.hasConsultation) {
      const sheetsBox = document.createElement('div');
      sheetsBox.className = 'history-sheets';
      box.appendChild(sheetsBox);
      loadHistorySheets(sheetsBox, row.visitId);
    }
  });
}

function humanSize(bytes) {
  if (bytes == null) return '—';
  if (bytes < 1024) return bytes + ' B';
  if (bytes < 1024 * 1024) return Math.round(bytes / 1024) + ' KB';
  return (bytes / (1024 * 1024)).toFixed(1) + ' MB';
}

async function loadAttachments(patientId) {
  const body = document.getElementById('attachments-body');
  const empty = document.getElementById('attachments-empty');
  body.innerHTML = '';
  const res = await api('/api/patients/' + patientId + '/attachments');
  if (!res.ok || !Array.isArray(res.body)) { empty.classList.remove('hidden'); return; }
  empty.classList.toggle('hidden', res.body.length > 0);
  const isDoctor = state.user && state.user.role === 'DOCTOR';
  res.body.forEach(a => {
    const tr = document.createElement('tr');
    const name = document.createElement('td');
    name.textContent = a.fileName;
    const size = document.createElement('td');
    size.innerHTML = '<span class="num"></span>';
    size.querySelector('.num').textContent = humanSize(a.sizeBytes);
    const when = document.createElement('td');
    when.innerHTML = '<span class="num"></span>';
    when.querySelector('.num').textContent = (a.createdAt || '').replace('T', ' ').substring(0, 16);
    const actions = document.createElement('td');
    if (canMedicalView()) {
      // Download: doctor, or granted staff (the API re-checks the grant).
      // Delete stays doctor-only, in the UI and at the API.
      const wrap = document.createElement('div');
      wrap.className = 'row-actions';
      const dl = document.createElement('button');
      dl.type = 'button'; dl.className = 'btn btn-ghost btn-sm';
      dl.textContent = t('download');
      dl.addEventListener('click', () => downloadAttachment(a.id, a.fileName));
      wrap.appendChild(dl);
      if (isDoctor) {
        const del = document.createElement('button');
        del.type = 'button'; del.className = 'btn btn-danger-ghost btn-sm';
        del.textContent = t('delete');
        del.addEventListener('click', async () => {
          if (!window.confirm(t('confirmDeleteAttachment'))) return;
          const r = await api('/api/attachments/' + a.id, { method: 'DELETE' });
          if (r.ok && state.currentPatient) loadAttachments(state.currentPatient.id);
        });
        wrap.appendChild(del);
      }
      actions.appendChild(wrap);
    }
    [name, size, when, actions].forEach(td => tr.appendChild(td));
    body.appendChild(tr);
  });
}

async function downloadAttachment(id, fileName) {
  const res = await fetch('/api/attachments/' + id + '/download', {
    headers: { 'Authorization': 'Bearer ' + state.token }
  });
  if (!res.ok) return;
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url; a.download = fileName || 'attachment';
  document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 3000);
}

document.getElementById('attach-file-input').addEventListener('change', async (e) => {
  const file = e.target.files && e.target.files[0];
  e.target.value = '';
  if (!file || !state.currentPatient) return;
  const msg = document.getElementById('attach-upload-msg');
  msg.textContent = '';
  const form = new FormData();
  form.append('file', file);
  const res = await fetch('/api/patients/' + state.currentPatient.id + '/attachments', {
    method: 'POST',
    headers: { 'Authorization': 'Bearer ' + state.token },
    body: form
  });
  if (res.ok) {
    msg.textContent = t('uploadOk');
    msg.className = 'attach-msg ok';
    loadAttachments(state.currentPatient.id);
  } else {
    msg.textContent = t('uploadFailed');
    msg.className = 'attach-msg err';
  }
});

/* ---------- Item 4: consultation sheet (doctor only — API enforces) ---------- */
function renderConsultHeader() {
  const p = state.consultPatient;
  const v = state.consultMeta || {};
  if (p) {
    document.getElementById('consult-patient-name').textContent = p.lastName + ' ' + p.firstName;
    const a = ageOf(p.birthDate);
    const parts = [
      t('fileNo') + ' ' + p.fileNo,
      a === null ? '' : t('age') + ' ' + a + ' ' + t('years'),
      p.phone || ''
    ].filter(Boolean);
    document.getElementById('consult-patient-meta').textContent = parts.join(' · ');
    const strip = document.getElementById('consult-allergies');
    if (p.allergies) {
      document.getElementById('consult-allergies-text').textContent = p.allergies;
      strip.classList.remove('hidden');
    } else {
      strip.classList.add('hidden');
    }
  }
  const vParts = [
    v.visitDate || '',
    v.queueNo != null ? t('queueNo') + ' ' + v.queueNo : '',
    v.reason || ''
  ].filter(Boolean);
  const meta = document.getElementById('consult-visit-meta');
  meta.textContent = '';
  meta.appendChild(document.createTextNode(vParts.join(' · ') + (vParts.length ? ' · ' : '')));
  if (v.status) meta.appendChild(statusBadge(v.status));
}

async function openConsultation(visitId, patientId, meta, returnView) {
  state.consultVisitId = visitId;
  state.consultPatientId = patientId;
  state.consultMeta = meta || {};
  state.consultReturn = returnView || 'visits';
  state.consultExists = false;
  document.getElementById('consult-saved').classList.add('hidden');
  hideError(document.getElementById('consult-error'));
  const pres = await api('/api/patients/' + patientId);
  if (pres.ok) state.consultPatient = pres.body;
  renderConsultHeader();
  const set = (id, val) => { document.getElementById(id).value = val || ''; };
  const res = await api('/api/visits/' + visitId + '/consultation');
  if (res.ok) {
    const c = res.body;
    state.consultExists = true;
    state.consultId = c.id;
    set('cf-complaint', c.complaint); set('cf-examination', c.examination);
    set('cf-diagnosis', c.diagnosis); set('cf-plan', c.plan);
    set('cf-temperature', c.temperature); set('cf-bloodpressure', c.bloodPressure);
    set('cf-pulse', c.pulse); set('cf-weight', c.weight); set('cf-height', c.height);
  } else {
    state.consultId = null;
    set('cf-complaint'); set('cf-examination'); set('cf-diagnosis'); set('cf-plan');
    set('cf-temperature'); set('cf-bloodpressure'); set('cf-pulse'); set('cf-weight'); set('cf-height');
  }
  resetRxBuilder();
  if (state.consultId && isDoctorUser()) loadConsultPrescriptions(state.consultId);
  else document.getElementById('rx-list').innerHTML = '';
  applyConsultReadOnly();
  showView('consultation');
  loadConsultSheets();
}

/** Read-only consultation view for granted staff: the doctor's exact
    rendering minus every action — form locked, no save, no print (a
    doctor's document action), no prescription builder, sheets read-only.
    Presentation only: the API refuses staff writes regardless. */
function applyConsultReadOnly() {
  const ro = !isDoctorUser();
  state.consultReadOnly = ro;
  document.querySelectorAll('#consult-form input, #consult-form textarea')
    .forEach(el => { el.disabled = ro; });
  const submitRow = document.querySelector('#consult-form .modal-actions');
  if (submitRow) submitRow.classList.toggle('hidden', ro);
  document.getElementById('consult-print-btn').classList.toggle('hidden', ro);
  const rxHead = document.querySelector('#view-consultation h4[data-i18n="prescription"]');
  if (rxHead) rxHead.classList.toggle('hidden', ro);
  document.getElementById('rx-rows').classList.toggle('hidden', ro);
  const rxActions = document.getElementById('rx-add-row').closest('.modal-actions');
  if (rxActions) rxActions.classList.toggle('hidden', ro);
  document.getElementById('rx-error').classList.toggle('hidden', ro);
  document.getElementById('rx-list').classList.toggle('hidden', ro);
}

document.getElementById('consult-back-btn').addEventListener('click', () => {
  if (state.consultReturn === 'patient-detail' && state.currentPatient) {
    showView('patient-detail');
    openPatient(state.currentPatient.id, true);
  } else {
    showView('visits');
  }
});

function sheetPayload() {
  const val = (id) => document.getElementById(id).value.trim() || null;
  return {
    complaint: val('cf-complaint'), examination: val('cf-examination'),
    diagnosis: val('cf-diagnosis'), plan: val('cf-plan'),
    temperature: val('cf-temperature'), bloodPressure: val('cf-bloodpressure'),
    pulse: val('cf-pulse'), weight: val('cf-weight'), height: val('cf-height')
  };
}

/** Saves the sheet if needed and guarantees state.consultId (a prescription hangs off a consultation row). */
async function ensureConsultation() {
  if (state.consultId) return true;
  const res = await api('/api/visits/' + state.consultVisitId + '/consultation', {
    method: 'PUT',
    body: JSON.stringify(sheetPayload())
  });
  if (!res.ok) return false;
  state.consultExists = true;
  state.consultId = res.body.id;
  return true;
}

document.getElementById('consult-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('consult-error'); hideError(err);
  const res = await api('/api/visits/' + state.consultVisitId + '/consultation', {
    method: state.consultExists ? 'PUT' : 'POST',
    body: JSON.stringify(sheetPayload())
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  state.consultExists = true;
  state.consultId = res.body.id;
  const saved = document.getElementById('consult-saved');
  const now = new Date();
  const pad = (n) => String(n).padStart(2, '0');
  saved.textContent = '✓ ' + t('savedOk') + ' ' + pad(now.getHours()) + ':' + pad(now.getMinutes());
  saved.classList.remove('hidden');
  loadConsultSheets();
});

/* ---------- Item 5: drug catalog ---------- */
async function loadDrugs() {
  const q = document.getElementById('drug-search').value.trim();
  const res = await api('/api/drugs' + (q ? '?q=' + encodeURIComponent(q) : ''));
  const body = document.getElementById('drugs-body');
  body.innerHTML = '';
  const empty = document.getElementById('drugs-empty');
  if (!res.ok || !Array.isArray(res.body)) { empty.classList.remove('hidden'); return; }
  empty.classList.toggle('hidden', res.body.length > 0);
  const isDoctor = state.user && state.user.role === 'DOCTOR';
  res.body.forEach(d => {
    const tr = document.createElement('tr');
    const ltrCell = (val) => {
      const td = document.createElement('td');
      td.innerHTML = '<span class="num"></span>';
      td.querySelector('.num').textContent = val || '—';
      return td;
    };
    tr.appendChild(ltrCell(d.dci));
    tr.appendChild(ltrCell(d.brandName));
    tr.appendChild(ltrCell(d.form));
    tr.appendChild(ltrCell(d.dosage));
    const instr = document.createElement('td');
    instr.textContent = d.defaultInstructions || '—';
    tr.appendChild(instr);
    const st = document.createElement('td');
    st.innerHTML = '<span class="badge ' + (d.active ? 'badge-on' : 'badge-off') + '"></span>';
    st.querySelector('.badge').textContent = d.active ? t('active') : t('inactive');
    tr.appendChild(st);
    const actions = document.createElement('td');
    if (isDoctor) {
      const wrap = document.createElement('div');
      wrap.className = 'row-actions';
      const editBtn = document.createElement('button');
      editBtn.type = 'button'; editBtn.className = 'btn btn-ghost btn-sm';
      editBtn.textContent = t('edit');
      editBtn.addEventListener('click', () => openDrugForm(d));
      wrap.appendChild(editBtn);
      const toggleBtn = document.createElement('button');
      toggleBtn.type = 'button';
      toggleBtn.className = 'btn ' + (d.active ? 'btn-danger-ghost' : 'btn-ghost') + ' btn-sm';
      toggleBtn.textContent = d.active ? t('deactivate') : t('activate');
      toggleBtn.addEventListener('click', async () => {
        if (d.active) {
          if (!window.confirm(t('confirmDeactivateDrug'))) return;
          const r = await api('/api/drugs/' + d.id, { method: 'DELETE' });
          if (r.ok) loadDrugs();
        } else {
          const r = await api('/api/drugs/' + d.id, {
            method: 'PUT',
            body: JSON.stringify({
              dci: d.dci, brandName: d.brandName, form: d.form, dosage: d.dosage,
              defaultInstructions: d.defaultInstructions, active: true
            })
          });
          if (r.ok) loadDrugs();
        }
      });
      wrap.appendChild(toggleBtn);
      actions.appendChild(wrap);
    }
    tr.appendChild(actions);
    body.appendChild(tr);
  });
}

document.getElementById('drug-search-btn').addEventListener('click', loadDrugs);
document.getElementById('drug-search').addEventListener('keydown', (e) => {
  if (e.key === 'Enter') { e.preventDefault(); loadDrugs(); }
});

const drugModal = document.getElementById('drug-modal');
function openDrugForm(drug) {
  state.editingDrugId = drug ? drug.id : null;
  document.getElementById('drug-modal-title').textContent = drug ? t('editDrug') : t('addDrug');
  const set = (id, v) => { document.getElementById(id).value = v || ''; };
  set('dm-dci', drug && drug.dci);
  set('dm-brand', drug && drug.brandName);
  set('dm-form', drug && drug.form);
  set('dm-dosage', drug && drug.dosage);
  set('dm-instructions', drug && drug.defaultInstructions);
  document.getElementById('dm-active').checked = drug ? !!drug.active : true;
  hideError(document.getElementById('drug-error'));
  drugModal.classList.remove('hidden');
}
document.getElementById('add-drug-btn').addEventListener('click', () => openDrugForm(null));
document.getElementById('drug-modal-close').addEventListener('click', () => drugModal.classList.add('hidden'));
document.getElementById('drug-modal-cancel').addEventListener('click', () => drugModal.classList.add('hidden'));
document.getElementById('drug-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('drug-error'); hideError(err);
  const val = (id) => document.getElementById(id).value.trim();
  const payload = {
    dci: val('dm-dci'), brandName: val('dm-brand'), form: val('dm-form'),
    dosage: val('dm-dosage'), defaultInstructions: val('dm-instructions') || null,
    active: document.getElementById('dm-active').checked
  };
  const editing = state.editingDrugId;
  const res = await api(editing ? '/api/drugs/' + editing : '/api/drugs', {
    method: editing ? 'PUT' : 'POST',
    body: JSON.stringify(payload)
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  drugModal.classList.add('hidden');
  e.target.reset();
  loadDrugs();
});

/* ---------- Item 5: clinic settings (doctor-only admin area) ---------- */
async function loadSettings() {
  if (!state.user || state.user.role !== 'DOCTOR') return;
  const res = await api('/api/admin/settings');
  if (!res.ok) return;
  const s = res.body;
  const set = (id, v) => { document.getElementById(id).value = v || ''; };
  set('set-clinic-name', s.clinicName);
  set('set-doctor-name', s.doctorName);
  set('set-specialty', s.specialty);
  set('set-phone', s.phone);
  set('set-address', s.address);
  set('set-fee', s.defaultFeeDzd);
  set('set-header', s.prescriptionHeader);
  set('set-footer', s.prescriptionFooter);
  set('set-hours', s.clinicHours);
  const tpl = s.prescriptionTemplate === 'LUXE' ? 'LUXE' : 'CLASSIC';
  document.querySelectorAll('input[name="set-template"]').forEach(r => { r.checked = r.value === tpl; });
  refreshLogoPreview(!!s.clinicLogo);
  loadBookingLink();
  loadCommsSettings();
}
document.getElementById('settings-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('settings-error'); hideError(err);
  const val = (id) => document.getElementById(id).value.trim();
  const tplEl = document.querySelector('input[name="set-template"]:checked');
  const res = await api('/api/admin/settings', {
    method: 'PUT',
    body: JSON.stringify({
      clinicName: val('set-clinic-name'), doctorName: val('set-doctor-name'),
      specialty: val('set-specialty'), phone: val('set-phone'),
      address: val('set-address'), defaultFeeDzd: val('set-fee'),
      prescriptionHeader: val('set-header'), prescriptionFooter: val('set-footer'),
      clinicHours: val('set-hours'),
      prescriptionTemplate: tplEl ? tplEl.value : 'CLASSIC'
    })
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  const saved = document.getElementById('settings-saved');
  saved.textContent = '✓ ' + t('savedOk');
  saved.classList.remove('hidden');
});

/* ---------- Item 5b: clinic logo upload / preview / remove ----------
   The logo is served by an authenticated endpoint, so the preview is
   fetched with the JWT header and shown as a blob URL (same pattern as
   the print flow). Upload is immediate, independent of the settings form. */
let logoBlobUrl = null;
async function refreshLogoPreview(hasLogo) {
  const img = document.getElementById('set-logo-preview');
  const none = document.getElementById('set-logo-none');
  const removeBtn = document.getElementById('set-logo-remove');
  if (logoBlobUrl) { URL.revokeObjectURL(logoBlobUrl); logoBlobUrl = null; }
  img.classList.add('hidden'); none.classList.remove('hidden'); removeBtn.classList.add('hidden');
  if (!hasLogo) return;
  const res = await fetch('/api/branding/logo', { headers: { 'Authorization': 'Bearer ' + state.token } });
  if (!res.ok) return;
  logoBlobUrl = URL.createObjectURL(await res.blob());
  img.src = logoBlobUrl;
  img.classList.remove('hidden'); none.classList.add('hidden'); removeBtn.classList.remove('hidden');
}
document.getElementById('set-logo-file').addEventListener('change', async (e) => {
  const file = e.target.files && e.target.files[0];
  const err = document.getElementById('logo-error'); hideError(err);
  e.target.value = '';
  if (!file) return;
  const form = new FormData();
  form.append('file', file);
  const res = await fetch('/api/admin/settings/logo', {
    method: 'POST',
    headers: { 'Authorization': 'Bearer ' + state.token },
    body: form
  });
  if (!res.ok) { showError(err, t('logoUploadFailed')); return; }
  const s = await res.json();
  refreshLogoPreview(!!s.clinicLogo);
});
document.getElementById('set-logo-remove').addEventListener('click', async () => {
  const err = document.getElementById('logo-error'); hideError(err);
  const res = await api('/api/admin/settings/logo', { method: 'DELETE' });
  if (!res.ok) { showError(err, t('genericError')); return; }
  refreshLogoPreview(false);
});

/* ---------- Phase 3, Item C1: public booking link (doctor's settings) ----------
   The block exists only while the BOOKING_COMMS licence is on (the modules
   list is already loaded for the dashboard); the /api/booking endpoints
   enforce the module flag AND the doctor role server-side regardless. */
function bookingModuleOn() {
  return state.modules.some(m => m.moduleCode === 'BOOKING_COMMS' && m.enabled);
}
function renderBookingLink(link) {
  const input = document.getElementById('booking-link-url');
  const none = document.getElementById('booking-link-none');
  const copyBtn = document.getElementById('booking-link-copy');
  if (link && link.url) {
    input.value = window.location.origin + link.url;
    input.classList.remove('hidden');
    none.classList.add('hidden');
    copyBtn.classList.remove('hidden');
  } else {
    input.value = '';
    input.classList.add('hidden');
    none.classList.remove('hidden');
    copyBtn.classList.add('hidden');
  }
}
async function loadBookingLink() {
  const block = document.getElementById('booking-link-block');
  if (!state.user || state.user.role !== 'DOCTOR') {
    block.classList.add('hidden');
    return;
  }
  if (!state.modules.length) {
    const mods = await api('/api/modules');
    if (mods.ok) state.modules = mods.body;
  }
  if (!bookingModuleOn()) {
    block.classList.add('hidden');
    return;
  }
  block.classList.remove('hidden');
  const res = await api('/api/booking/link');
  if (res.ok) renderBookingLink(res.body);
}
document.getElementById('booking-link-copy').addEventListener('click', async () => {
  const input = document.getElementById('booking-link-url');
  const msg = document.getElementById('booking-link-msg');
  try {
    await navigator.clipboard.writeText(input.value);
  } catch (e) {
    input.select();
    document.execCommand('copy');
  }
  msg.textContent = t('copied');
  msg.classList.remove('hidden');
});
document.getElementById('booking-link-regen').addEventListener('click', async () => {
  if (!window.confirm(t('regenerateLinkConfirm'))) return;
  const msg = document.getElementById('booking-link-msg');
  const res = await api('/api/booking/link/regenerate', { method: 'POST' });
  if (!res.ok) { msg.textContent = t('genericError'); msg.classList.remove('hidden'); return; }
  msg.classList.add('hidden');
  renderBookingLink(res.body);
});

/* ---------- Phase 3, Item C2: messaging settings (doctor, module-gated) ----------
   Secrets are write-only: the GET returns {set, last4}; the password fields
   stay empty and only their placeholder reports the stored state. A secret
   field left empty on save keeps the stored value; «مسح المحفوظ» wipes it
   by sending the literal __CLEAR__. */
function commsSecretPlaceholder(set, last4) {
  return set ? t('secretSaved') + (last4 ? ' ••••' + last4 : '') : t('secretNotSet');
}
async function loadCommsSettings() {
  const block = document.getElementById('comms-block');
  if (!state.user || state.user.role !== 'DOCTOR') {
    block.classList.add('hidden');
    return;
  }
  if (!state.modules.length) {
    const mods = await api('/api/modules');
    if (mods.ok) state.modules = mods.body;
  }
  if (!bookingModuleOn()) {
    block.classList.add('hidden');
    return;
  }
  const res = await api('/api/comms/settings');
  if (!res.ok) {
    block.classList.add('hidden');
    return;
  }
  block.classList.remove('hidden');
  renderCommsSettings(res.body);
}
function renderCommsSettings(s) {
  const set = (id, v) => { document.getElementById(id).value = v || ''; };
  document.getElementById('comms-wa-enabled').checked = !!s.waEnabled;
  set('comms-wa-phone-id', s.waPhoneNumberId);
  const token = document.getElementById('comms-wa-token');
  token.value = '';
  token.placeholder = commsSecretPlaceholder(s.waAccessTokenSet, s.waAccessTokenLast4);
  document.getElementById('comms-wa-token-clear').classList.toggle('hidden', !s.waAccessTokenSet);
  set('comms-tpl-confirmation', s.waTemplateConfirmation);
  set('comms-tpl-reminder', s.waTemplateReminder);
  set('comms-tpl-delay', s.waTemplateDelay);
  set('comms-tpl-lang', s.waTemplateLang);
  document.getElementById('comms-sms-enabled').checked = !!s.smsEnabled;
  set('comms-sms-url', s.smsApiUrl);
  const key = document.getElementById('comms-sms-key');
  key.value = '';
  key.placeholder = commsSecretPlaceholder(s.smsApiKeySet, s.smsApiKeyLast4);
  document.getElementById('comms-sms-key-clear').classList.toggle('hidden', !s.smsApiKeySet);
  set('comms-sms-sender', s.smsSenderId);
}
document.getElementById('comms-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('comms-error');
  hideError(err);
  const val = (id) => document.getElementById(id).value;
  const body = {
    waEnabled: document.getElementById('comms-wa-enabled').checked,
    waPhoneNumberId: val('comms-wa-phone-id'),
    waTemplateConfirmation: val('comms-tpl-confirmation'),
    waTemplateReminder: val('comms-tpl-reminder'),
    waTemplateDelay: val('comms-tpl-delay'),
    waTemplateLang: val('comms-tpl-lang'),
    smsEnabled: document.getElementById('comms-sms-enabled').checked,
    smsApiUrl: val('comms-sms-url'),
    smsSenderId: val('comms-sms-sender'),
  };
  const token = val('comms-wa-token');
  if (token) body.waAccessToken = token;
  const key = val('comms-sms-key');
  if (key) body.smsApiKey = key;
  const res = await api('/api/comms/settings', { method: 'PUT', body: JSON.stringify(body) });
  if (!res.ok) { showError(err, t('genericError')); return; }
  renderCommsSettings(res.body);
  const saved = document.getElementById('comms-saved');
  saved.textContent = t('commsSaved');
  saved.classList.remove('hidden');
  setTimeout(() => saved.classList.add('hidden'), 3000);
});
async function clearCommsSecret(field) {
  const body = {};
  body[field] = '__CLEAR__';
  const res = await api('/api/comms/settings', { method: 'PUT', body: JSON.stringify(body) });
  if (res.ok) renderCommsSettings(res.body);
}
document.getElementById('comms-wa-token-clear').addEventListener('click', () => clearCommsSecret('waAccessToken'));
document.getElementById('comms-sms-key-clear').addEventListener('click', () => clearCommsSecret('smsApiKey'));
document.getElementById('comms-test-send').addEventListener('click', async () => {
  const out = document.getElementById('comms-test-result');
  const channel = document.getElementById('comms-test-channel').value;
  const phone = document.getElementById('comms-test-phone').value;
  const res = await api('/api/comms/test', { method: 'POST', body: JSON.stringify({ channel, phone }) });
  out.classList.remove('hidden');
  if (!res.ok) {
    out.textContent = t('testFailed') + ' — ' + (res.body && res.body.error ? res.body.error : t('genericError'));
    return;
  }
  out.textContent = res.body.status === 'SENT'
    ? t('testSent')
    : t('testFailed') + (res.body.errorSummary ? ' — ' + res.body.errorSummary : '');
});

/* ---------- Item 5: prescriptions ---------- */
async function openPrint(prescriptionId, size) {
  const res = await fetch('/api/prescriptions/' + prescriptionId + '/print?size=' + size, {
    headers: { 'Authorization': 'Bearer ' + state.token }
  });
  if (!res.ok) return;
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  window.open(url, '_blank');
  setTimeout(() => URL.revokeObjectURL(url), 60000);
  // printed_count changed server-side: refresh whichever lists are on screen
  setTimeout(() => {
    if (state.consultId && !document.getElementById('view-consultation').classList.contains('hidden')) {
      loadConsultPrescriptions(state.consultId);
    }
    if (state.currentPatient && !document.getElementById('view-patient-detail').classList.contains('hidden')) {
      loadPatientPrescriptions(state.currentPatient.id);
    }
  }, 800);
}

function rxItemLine(item, index) {
  const line = document.createElement('div');
  line.className = 'rx-item-line';
  const head = document.createElement('span');
  head.className = 'rx-item-head ltr';
  let headText = (index + 1) + '. ' + (item.dci || '');
  if (item.brandName) headText += ' (' + item.brandName + ')';
  const formDosage = [item.form, item.dosage].filter(Boolean).join(' · ');
  if (formDosage && !item.freeText) headText += ' — ' + formDosage;
  if (item.freeText && item.dosage) headText += ' — ' + item.dosage;
  head.textContent = headText;
  line.appendChild(head);
  if (item.freeText) {
    const mark = document.createElement('span');
    mark.className = 'badge badge-bronze';
    mark.textContent = t('freeText');
    line.appendChild(mark);
  }
  const parts = [];
  if (item.frequency) parts.push(t('frequency') + ' : ' + item.frequency);
  if (item.duration) parts.push(t('duration') + ' : ' + item.duration);
  if (item.quantity) parts.push(t('quantity') + ' : ' + item.quantity);
  if (item.instructions) parts.push(t('instructions') + ' : ' + item.instructions);
  if (parts.length) {
    const poso = document.createElement('span');
    poso.className = 'rx-item-poso';
    poso.textContent = parts.join(' · ');
    line.appendChild(poso);
  }
  return line;
}

function rxCard(p, withReprescribe) {
  const card = document.createElement('div');
  card.className = 'rx-card';
  const head = document.createElement('div');
  head.className = 'rx-card-head';
  const meta = document.createElement('span');
  meta.className = 'rx-card-meta';
  const dateText = p.visitDate || (p.createdAt || '').substring(0, 10);
  meta.innerHTML = '<span class="num"></span>';
  meta.querySelector('.num').textContent = dateText;
  meta.appendChild(document.createTextNode(' · ' + p.items.length + ' ' + t('itemsCount')
    + ' · ' + t('printedCount') + ' ×' + p.printedCount));
  head.appendChild(meta);
  const actions = document.createElement('div');
  actions.className = 'row-actions';
  const bA5 = visitActionButton(t('printA5'), 'btn-ghost', () => openPrint(p.id, 'A5'));
  const bA4 = visitActionButton(t('printA4'), 'btn-ghost', () => openPrint(p.id, 'A4'));
  actions.appendChild(bA5); actions.appendChild(bA4);
  if (withReprescribe) {
    actions.appendChild(visitActionButton(t('represcribe'), 'btn-ghost', () => openRxDup(p.id)));
  }
  head.appendChild(actions);
  card.appendChild(head);
  p.items.forEach((item, i) => card.appendChild(rxItemLine(item, i)));
  return card;
}

async function loadConsultPrescriptions(consultationId) {
  const box = document.getElementById('rx-list');
  box.innerHTML = '';
  const res = await api('/api/consultations/' + consultationId + '/prescriptions');
  if (!res.ok || !Array.isArray(res.body)) return;
  res.body.forEach(p => box.appendChild(rxCard(p, false)));
}

/* ----- Prescription builder (inside the consultation sheet) ----- */
function resetRxBuilder() {
  const box = document.getElementById('rx-rows');
  box.innerHTML = '';
  hideError(document.getElementById('rx-error'));
  document.getElementById('rx-saved').classList.add('hidden');
  addRxRow();
}

function addRxRow() {
  const box = document.getElementById('rx-rows');
  const row = document.createElement('div');
  row.className = 'rx-row';
  row._drugId = null;

  const top = document.createElement('div');
  top.className = 'rx-row-top';
  const search = document.createElement('input');
  search.className = 'input rx-search';
  search.type = 'text';
  search.dir = 'ltr';
  search.placeholder = t('searchDrugs');
  search.autocomplete = 'off';
  const freeLabel = document.createElement('label');
  freeLabel.className = 'rx-free';
  const freeCheck = document.createElement('input');
  freeCheck.type = 'checkbox';
  freeCheck.className = 'rx-free-check';
  freeLabel.appendChild(freeCheck);
  freeLabel.appendChild(document.createTextNode(' ' + t('freeText')));
  const remove = document.createElement('button');
  remove.type = 'button';
  remove.className = 'btn btn-danger-ghost btn-sm';
  remove.textContent = t('delete');
  remove.addEventListener('click', () => row.remove());
  top.appendChild(search); top.appendChild(freeLabel); top.appendChild(remove);
  row.appendChild(top);

  const results = document.createElement('div');
  results.className = 'picker-results hidden';
  row.appendChild(results);
  const chosen = document.createElement('div');
  chosen.className = 'picker-chosen hidden';
  row.appendChild(chosen);
  const freeInput = document.createElement('input');
  freeInput.className = 'input rx-freetext hidden';
  freeInput.type = 'text';
  freeInput.maxLength = 255;
  freeInput.placeholder = t('freeText');
  row.appendChild(freeInput);

  const fields = document.createElement('div');
  fields.className = 'rx-fields';
  const mk = (cls, ph, ltr) => {
    const inp = document.createElement('input');
    inp.className = 'input ' + cls;
    inp.type = 'text';
    inp.placeholder = ph;
    if (ltr) inp.dir = 'ltr';
    return inp;
  };
  const dosageInp = mk('rx-dosage', t('dosage'), true);
  const freqInp = mk('rx-frequency', t('frequency'), false);
  const durInp = mk('rx-duration', t('duration'), false);
  const qtyInp = mk('rx-quantity', t('quantity'), false);
  const instrInp = mk('rx-instructions', t('instructions'), false);
  [dosageInp, freqInp, durInp, qtyInp, instrInp].forEach(i => fields.appendChild(i));
  row.appendChild(fields);

  let timer = null;
  search.addEventListener('input', () => {
    row._drugId = null;
    chosen.classList.add('hidden');
    clearTimeout(timer);
    const q = search.value.trim();
    if (!q) { results.classList.add('hidden'); results.innerHTML = ''; return; }
    timer = setTimeout(async () => {
      const res = await api('/api/drugs?activeOnly=true&q=' + encodeURIComponent(q));
      results.innerHTML = '';
      if (!res.ok || !Array.isArray(res.body) || res.body.length === 0) { results.classList.add('hidden'); return; }
      res.body.slice(0, 8).forEach(d => {
        const item = document.createElement('button');
        item.type = 'button';
        item.className = 'picker-item';
        const label = document.createElement('span');
        label.textContent = d.dci + ' — ' + d.brandName;
        const meta = document.createElement('span');
        meta.className = 'num';
        meta.textContent = [d.form, d.dosage].filter(Boolean).join(' · ');
        item.appendChild(label); item.appendChild(meta);
        item.addEventListener('click', () => {
          row._drugId = d.id;
          search.value = d.dci + ' — ' + d.brandName;
          results.classList.add('hidden');
          chosen.textContent = d.dci + ' (' + d.brandName + ') — ' + [d.form, d.dosage].filter(Boolean).join(' · ');
          chosen.classList.remove('hidden');
          if (!dosageInp.value && d.dosage) dosageInp.value = d.dosage;
          if (!instrInp.value && d.defaultInstructions) instrInp.value = d.defaultInstructions;
        });
        results.appendChild(item);
      });
      results.classList.remove('hidden');
    }, 250);
  });

  freeCheck.addEventListener('change', () => {
    const free = freeCheck.checked;
    search.classList.toggle('hidden', free);
    results.classList.add('hidden');
    if (free) { chosen.classList.add('hidden'); row._drugId = null; }
    freeInput.classList.toggle('hidden', !free);
  });

  box.appendChild(row);
  return row;
}

document.getElementById('rx-add-row').addEventListener('click', () => addRxRow());

function collectRxItems() {
  const items = [];
  let invalid = false;
  document.querySelectorAll('#rx-rows .rx-row').forEach(row => {
    const val = (cls) => row.querySelector('.' + cls).value.trim();
    const free = row.querySelector('.rx-free-check').checked;
    const item = {
      dosage: val('rx-dosage') || null,
      frequency: val('rx-frequency') || null,
      duration: val('rx-duration') || null,
      quantity: val('rx-quantity') || null,
      instructions: val('rx-instructions') || null
    };
    const hasFields = item.dosage || item.frequency || item.duration || item.quantity || item.instructions;
    if (free) {
      const name = val('rx-freetext');
      if (!name && !hasFields) return; // untouched row
      if (!name) { invalid = true; return; }
      item.freeText = name;
    } else if (row._drugId) {
      item.drugId = row._drugId;
    } else {
      if (!hasFields && !row.querySelector('.rx-search').value.trim()) return; // untouched row
      invalid = true; return;
    }
    items.push(item);
  });
  return { items, invalid };
}

document.getElementById('rx-save').addEventListener('click', async () => {
  const err = document.getElementById('rx-error'); hideError(err);
  const { items, invalid } = collectRxItems();
  if (invalid) { showError(err, t('rxChooseDrug')); return; }
  if (items.length === 0) { showError(err, t('rxNeedsItem')); return; }
  if (!await ensureConsultation()) { showError(err, t('genericError')); return; }
  const res = await api('/api/consultations/' + state.consultId + '/prescriptions', {
    method: 'POST',
    body: JSON.stringify({ items })
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  const saved = document.getElementById('rx-saved');
  saved.textContent = '✓ ' + t('savedOk');
  saved.classList.remove('hidden');
  resetRxBuilder();
  document.getElementById('rx-saved').classList.remove('hidden');
  loadConsultPrescriptions(state.consultId);
});

/* ----- Patient prescription history + re-prescribe ----- */
async function loadPatientPrescriptions(patientId) {
  const block = document.getElementById('patient-rx-block');
  const isDoctor = state.user && state.user.role === 'DOCTOR';
  block.classList.toggle('hidden', !isDoctor);
  if (!isDoctor) return;
  const box = document.getElementById('patient-prescriptions');
  const empty = document.getElementById('patient-prescriptions-empty');
  box.innerHTML = '';
  const res = await api('/api/patients/' + patientId + '/prescriptions');
  if (!res.ok || !Array.isArray(res.body)) { empty.classList.remove('hidden'); return; }
  empty.classList.toggle('hidden', res.body.length > 0);
  res.body.forEach(p => box.appendChild(rxCard(p, true)));
}

const rxdupModal = document.getElementById('rxdup-modal');
function openRxDup(sourceId) {
  state.rxSourceId = sourceId;
  const select = document.getElementById('rxdup-target');
  select.innerHTML = '';
  const today = isoDate(new Date());
  const candidates = (state.lastHistory || []).filter(row =>
    row.visitDate === today && row.hasConsultation
    && (row.status === 'IN_CONSULT' || row.status === 'DONE'));
  candidates.forEach(row => {
    const opt = document.createElement('option');
    opt.value = row.visitId;
    opt.textContent = row.visitDate + ' · ' + t('status' + row.status.charAt(0)
      + row.status.slice(1).toLowerCase().replace(/_([a-z])/g, (m, c) => c.toUpperCase()))
      + (row.reason ? ' · ' + row.reason : '');
    select.appendChild(opt);
  });
  const none = candidates.length === 0;
  document.getElementById('rxdup-hint').classList.toggle('hidden', !none);
  document.getElementById('rxdup-confirm').disabled = none;
  select.disabled = none;
  hideError(document.getElementById('rxdup-error'));
  rxdupModal.classList.remove('hidden');
}
document.getElementById('rxdup-modal-close').addEventListener('click', () => rxdupModal.classList.add('hidden'));
document.getElementById('rxdup-modal-cancel').addEventListener('click', () => rxdupModal.classList.add('hidden'));
document.getElementById('rxdup-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('rxdup-error'); hideError(err);
  const visitId = document.getElementById('rxdup-target').value;
  if (!visitId || !state.rxSourceId) return;
  const sheet = await api('/api/visits/' + visitId + '/consultation');
  if (!sheet.ok) { showError(err, t('genericError')); return; }
  const res = await api('/api/prescriptions/' + state.rxSourceId + '/duplicate', {
    method: 'POST',
    body: JSON.stringify({ consultationId: sheet.body.id })
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  rxdupModal.classList.add('hidden');
  if (state.currentPatient) loadPatientPrescriptions(state.currentPatient.id);
});

/* ---------- Item 6: cash register (payments, balances, daily closing) ---------- */
function cashDay() {
  if (!state.cashDate) state.cashDate = isoDate(new Date());
  return state.cashDate;
}
function money(v) { return (v == null ? '—' : v) + ' ' + t('currency'); }

async function openReceipt(paymentId) {
  const res = await fetch('/api/payments/' + paymentId + '/receipt', {
    headers: { 'Authorization': 'Bearer ' + state.token }
  });
  if (!res.ok) return;
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  window.open(url, '_blank');
  setTimeout(() => URL.revokeObjectURL(url), 60000);
}

async function loadCash() {
  const day = cashDay();
  const dateInput = document.getElementById('cash-date');
  if (dateInput.value !== day) dateInput.value = day;
  const listRes = await api('/api/payments?date=' + encodeURIComponent(day));
  const dayRes = await api('/api/cash/day?date=' + encodeURIComponent(day));
  if (dayRes.ok) {
    const d = dayRes.body;
    document.getElementById('cash-stat-count').textContent = d.receiptsCount;
    document.getElementById('cash-stat-due').textContent = money(d.totalDue);
    document.getElementById('cash-stat-paid').textContent = money(d.totalPaid);
    const closedEl = document.getElementById('cash-stat-closed');
    const subEl = document.getElementById('cash-stat-closed-sub');
    closedEl.textContent = d.closed ? t('closed') : t('notClosed');
    subEl.textContent = d.closed && d.closing
      ? t('countedCash') + ' : ' + money(d.closing.countedPaid)
      : '';
    document.getElementById('cash-close-btn').disabled = d.closed;
    document.getElementById('cash-counted').disabled = d.closed;
    if (d.closed) document.getElementById('cash-close-done').classList.add('hidden');
  }
  const body = document.getElementById('cash-body');
  body.innerHTML = '';
  const empty = document.getElementById('cash-empty');
  if (!listRes.ok || !Array.isArray(listRes.body)) { empty.classList.remove('hidden'); return; }
  empty.classList.toggle('hidden', listRes.body.length > 0);
  listRes.body.forEach(p => body.appendChild(cashRow(p)));
}

function cashRow(p) {
  const tr = document.createElement('tr');
  const numCell = (val) => {
    const td = document.createElement('td');
    td.innerHTML = '<span class="num"></span>';
    td.querySelector('.num').textContent = val;
    return td;
  };
  tr.appendChild(numCell(p.receiptNo));
  const patient = document.createElement('td');
  patient.textContent = p.patientName;
  if (p.freeControle) {
    const badge = document.createElement('span');
    badge.className = 'badge badge-bronze';
    badge.textContent = t('freeControle');
    patient.appendChild(document.createTextNode(' '));
    patient.appendChild(badge);
  }
  tr.appendChild(patient);
  tr.appendChild(numCell(p.visitDate || '—'));
  tr.appendChild(numCell(p.amountDue));
  tr.appendChild(numCell(p.amountPaid));
  const by = document.createElement('td');
  by.textContent = p.receivedByName || '—';
  tr.appendChild(by);
  const act = document.createElement('td');
  act.appendChild(visitActionButton(t('printReceipt'), 'btn-ghost', () => openReceipt(p.id)));
  tr.appendChild(act);
  return tr;
}

function shiftCashDay(delta) {
  const d = new Date(cashDay() + 'T00:00:00');
  d.setDate(d.getDate() + delta);
  state.cashDate = isoDate(d);
  loadCash();
}
document.getElementById('cash-prev-day').addEventListener('click', () => shiftCashDay(-1));
document.getElementById('cash-next-day').addEventListener('click', () => shiftCashDay(1));
document.getElementById('cash-today').addEventListener('click', () => { state.cashDate = isoDate(new Date()); loadCash(); });
document.getElementById('cash-refresh').addEventListener('click', loadCash);
document.getElementById('cash-date').addEventListener('change', (e) => {
  if (e.target.value) { state.cashDate = e.target.value; loadCash(); }
});

/* ----- Daily closing (doctor only in UI — the API enforces it) ----- */
document.getElementById('cash-close-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('cash-close-error'); hideError(err);
  const counted = parseInt(document.getElementById('cash-counted').value, 10);
  if (isNaN(counted) || counted < 0) { showError(err, t('genericError')); return; }
  const res = await api('/api/cash/close', {
    method: 'POST',
    body: JSON.stringify({ date: cashDay(), countedPaid: counted })
  });
  if (!res.ok) {
    if (res.body && res.body.error === 'CLOSING_DIFFERENCE') {
      showError(err, t('genericError') + ' — ' + t('differenceIs') + ' : '
        + res.body.difference + ' ' + t('currency')
        + ' (' + t('totalPaid') + ' : ' + res.body.totalPaid + ' ' + t('currency') + ')');
    } else {
      showError(err, t('genericError'));
    }
    return;
  }
  const done = document.getElementById('cash-close-done');
  done.textContent = '✓ ' + t('closed');
  done.classList.remove('hidden');
  loadCash();
});

/* ----- New payment modal ----- */
const payModal = document.getElementById('pay-modal');

async function onPayPatientChosen(patientId) {
  state.payPatientId = patientId;
  state.payBalanceBefore = 0;
  state.payVisits = [];
  const line = document.getElementById('pay-balance-line');
  const select = document.getElementById('pay-visit');
  select.innerHTML = '';
  const none = document.createElement('option');
  none.value = '';
  none.textContent = t('noVisitOption');
  select.appendChild(none);
  if (!patientId) { line.classList.add('hidden'); updatePayAfterLine(); return; }
  const bal = await api('/api/patients/' + patientId + '/balance');
  if (bal.ok) {
    state.payBalanceBefore = bal.body.balance;
    line.textContent = t('balanceBefore') + ' : ' + money(bal.body.balance)
      + ' (' + t('totalDue') + ' ' + bal.body.totalDue + ' · ' + t('totalPaid') + ' ' + bal.body.totalPaid + ')';
    line.classList.remove('hidden');
  }
  const hist = await api('/api/patients/' + patientId + '/visits');
  if (hist.ok && Array.isArray(hist.body)) {
    state.payVisits = hist.body;
    hist.body.forEach(v => {
      const opt = document.createElement('option');
      opt.value = v.visitId;
      opt.textContent = (v.visitDate || '') + (v.reason ? ' · ' + v.reason : '')
        + (v.feeDzd != null ? ' · ' + t('feeWord') + ' ' + v.feeDzd : '');
      select.appendChild(opt);
    });
  }
  await loadPayStages(patientId);
  updatePayAfterLine();
}

/* Item D2: the optional treatment-stage attribution. The select lists the
   patient's BILLED stages that still have a remaining balance (label:
   plan — stage — remaining); it stays hidden when there are none or when
   the DENTAL module is off. Picking a stage zeroes the due field: the due
   already exists as the stage's billing receipt, this payment settles it. */
async function loadPayStages(patientId) {
  const field = document.getElementById('pay-stage-field');
  const select = document.getElementById('pay-stage');
  select.innerHTML = '';
  const none = document.createElement('option');
  none.value = '';
  none.textContent = t('noStageOption');
  select.appendChild(none);
  field.classList.add('hidden');
  if (!patientId) return;
  if (!state.modules.length) {
    const mods = await api('/api/modules');
    if (mods.ok) state.modules = mods.body;
  }
  if (!dentalModuleOn()) return;
  const res = await api('/api/dental/patients/' + patientId + '/plans');
  if (!res.ok || !Array.isArray(res.body)) return;
  let count = 0;
  res.body.forEach(plan => {
    (plan.stages || []).forEach(s => {
      if (s.status === 'BILLED' && s.remainingDzd > 0) {
        const opt = document.createElement('option');
        opt.value = s.id;
        opt.textContent = plan.title + ' — ' + s.title + ' — '
          + t('planRemaining') + ' ' + money(s.remainingDzd);
        select.appendChild(opt);
        count++;
      }
    });
  });
  if (count > 0) field.classList.remove('hidden');
}

document.getElementById('pay-stage').addEventListener('change', (e) => {
  if (e.target.value) document.getElementById('pay-due').value = 0;
  updatePayAfterLine();
});

const payPicker = wirePatientPicker('pay', (id) => { onPayPatientChosen(id); });

function payDueValue() {
  const v = parseInt(document.getElementById('pay-due').value, 10);
  return isNaN(v) ? 0 : v;
}
function payPaidValue() {
  const v = parseInt(document.getElementById('pay-paid').value, 10);
  return isNaN(v) ? 0 : v;
}
function updatePayAfterLine() {
  const line = document.getElementById('pay-after-line');
  if (!state.payPatientId) { line.classList.add('hidden'); return; }
  const after = state.payBalanceBefore + payDueValue() - payPaidValue();
  line.textContent = t('balanceAfterPreview') + ' : ' + money(after);
  line.classList.remove('hidden');
}
document.getElementById('pay-due').addEventListener('input', updatePayAfterLine);
document.getElementById('pay-paid').addEventListener('input', updatePayAfterLine);

document.getElementById('pay-visit').addEventListener('change', (e) => {
  const visit = state.payVisits.find(v => String(v.visitId) === e.target.value);
  if (visit && visit.feeDzd != null) {
    document.getElementById('pay-due').value = visit.feeDzd;
  } else if (state.payDefaultFee != null) {
    document.getElementById('pay-due').value = state.payDefaultFee;
  }
  updatePayAfterLine();
});

document.getElementById('pay-free').addEventListener('change', (e) => {
  const due = document.getElementById('pay-due');
  if (e.target.checked) { due.value = 0; due.disabled = true; }
  else { due.disabled = false; }
  updatePayAfterLine();
});

document.getElementById('add-payment-btn').addEventListener('click', async () => {
  payPicker.reset();
  state.payPatientId = null;
  state.payBalanceBefore = 0;
  document.getElementById('pay-balance-line').classList.add('hidden');
  document.getElementById('pay-after-line').classList.add('hidden');
  const select = document.getElementById('pay-visit');
  select.innerHTML = '';
  const none = document.createElement('option');
  none.value = ''; none.textContent = t('noVisitOption');
  select.appendChild(none);
  const stageSelect = document.getElementById('pay-stage');
  stageSelect.innerHTML = '';
  const stageNone = document.createElement('option');
  stageNone.value = ''; stageNone.textContent = t('noStageOption');
  stageSelect.appendChild(stageNone);
  document.getElementById('pay-stage-field').classList.add('hidden');
  document.getElementById('pay-free').checked = false;
  const due = document.getElementById('pay-due');
  due.disabled = false; due.value = '';
  document.getElementById('pay-paid').value = '';
  hideError(document.getElementById('pay-error'));
  // Prefill the due with the settings default fee (readable via the till endpoint).
  const fee = await api('/api/payments/default-fee');
  state.payDefaultFee = fee.ok ? fee.body.defaultFeeDzd : null;
  if (state.payDefaultFee != null) due.value = state.payDefaultFee;
  payModal.classList.remove('hidden');
});
document.getElementById('pay-modal-close').addEventListener('click', () => payModal.classList.add('hidden'));
document.getElementById('pay-modal-cancel').addEventListener('click', () => payModal.classList.add('hidden'));

document.getElementById('pay-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('pay-error'); hideError(err);
  if (!state.payPatientId) { showError(err, t('payChoosePatient')); return; }
  const visitVal = document.getElementById('pay-visit').value;
  const stageVal = document.getElementById('pay-stage').value;
  const res = await api('/api/payments', {
    method: 'POST',
    body: JSON.stringify({
      patientId: state.payPatientId,
      visitId: visitVal ? Number(visitVal) : null,
      amountDue: payDueValue(),
      amountPaid: payPaidValue(),
      freeControle: document.getElementById('pay-free').checked,
      treatmentStageId: stageVal ? Number(stageVal) : null
    })
  });
  if (!res.ok) {
    const code = res.body && res.body.error;
    showError(err, code === 'DAY_CLOSED' ? t('dayClosedError')
      : code === 'OVERPAYMENT' ? t('overpaymentError')
      : code === 'FREE_CONTROLE_DUE' ? t('freeControleDueError')
      : t('genericError'));
    return;
  }
  payModal.classList.add('hidden');
  openReceipt(res.body.id);
  if (!document.getElementById('view-cash').classList.contains('hidden')) loadCash();
  if (state.currentPatient && state.currentPatient.id === state.payPatientId
      && !document.getElementById('view-patient-detail').classList.contains('hidden')) {
    loadPatientBalance(state.currentPatient.id);
    loadTreatmentPlans(state.currentPatient.id);
  }
});

/* ----- Patient balance block (patient detail) ----- */
async function loadPatientBalance(patientId) {
  const grid = document.getElementById('patient-balance');
  const body = document.getElementById('patient-payments-body');
  const empty = document.getElementById('patient-payments-empty');
  grid.innerHTML = ''; body.innerHTML = '';
  const bal = await api('/api/patients/' + patientId + '/balance');
  if (bal.ok) {
    detailItem(grid, t('totalDue'), money(bal.body.totalDue));
    detailItem(grid, t('totalPaid'), money(bal.body.totalPaid));
    detailItem(grid, t('balance'), money(bal.body.balance));
  }
  const res = await api('/api/patients/' + patientId + '/payments');
  if (!res.ok || !Array.isArray(res.body)) { empty.classList.remove('hidden'); return; }
  empty.classList.toggle('hidden', res.body.length > 0);
  res.body.forEach(p => {
    const tr = document.createElement('tr');
    const numCell = (val) => {
      const td = document.createElement('td');
      td.innerHTML = '<span class="num"></span>';
      td.querySelector('.num').textContent = val;
      return td;
    };
    tr.appendChild(numCell(p.receiptNo));
    tr.appendChild(numCell((p.createdAt || '').replace('T', ' ').substring(0, 16)));
    tr.appendChild(numCell(p.amountDue));
    tr.appendChild(numCell(p.amountPaid));
    tr.appendChild(numCell(p.balanceAfter));
    const act = document.createElement('td');
    const wrap = document.createElement('div');
    wrap.className = 'row-actions';
    if (p.freeControle) {
      const badge = document.createElement('span');
      badge.className = 'badge badge-bronze';
      badge.textContent = t('freeControle');
      wrap.appendChild(badge);
    }
    wrap.appendChild(visitActionButton(t('printReceipt'), 'btn-ghost', () => openReceipt(p.id)));
    act.appendChild(wrap);
    tr.appendChild(act);
    body.appendChild(tr);
  });
}

boot();

  /* ---------- Item 7: basic reports (day/month activity, income, no-show rate) ---------- */
function repMonthNow() {
  const d = new Date();
  return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0');
}
function repPeriod() {
  if (state.repMode === 'month') {
    if (!state.repMonth) state.repMonth = repMonthNow();
    return { month: state.repMonth };
  }
  if (!state.repDate) state.repDate = isoDate(new Date());
  return { date: state.repDate };
}

async function loadReports() {
  const isMonth = state.repMode === 'month';
  const period = repPeriod();
  const dateInput = document.getElementById('rep-date');
  const monthInput = document.getElementById('rep-month');
  dateInput.classList.toggle('hidden', isMonth);
  monthInput.classList.toggle('hidden', !isMonth);
  if (!isMonth && dateInput.value !== period.date) dateInput.value = period.date;
  if (isMonth && monthInput.value !== period.month) monthInput.value = period.month;

  const path = isMonth
    ? '/api/reports/summary?month=' + encodeURIComponent(period.month)
    : '/api/reports/summary?date=' + encodeURIComponent(period.date);
  const res = await api(path);
  if (!res.ok) return;
  const r = res.body;

  document.getElementById('rep-stat-visits').textContent = r.visitsTotal;
  document.getElementById('rep-stat-done').textContent = r.visitsByStatus.done;
  document.getElementById('rep-stat-noshow').textContent = r.visitsByStatus.noShow;
  const rateEl = document.getElementById('rep-stat-rate');
  rateEl.textContent = (Math.round(r.noShowRate * 10) / 10).toFixed(1) + ' %';
  rateEl.classList.toggle('rate-bronze', r.noShowRate > 0);
  document.getElementById('rep-stat-rate-sub').textContent =
    r.visitsByStatus.noShow + ' / ' + r.noShowEligible + ' ' + t('noShowOf');
  document.getElementById('rep-stat-newpatients').textContent = r.newPatients;
  document.getElementById('rep-stat-consultations').textContent = r.consultationsCount;
  document.getElementById('rep-stat-prescriptions').textContent = r.prescriptionsCount;
  document.getElementById('rep-stat-due').textContent = money(r.income.totalDue);
  document.getElementById('rep-stat-paid').textContent = money(r.income.totalPaid);
  document.getElementById('rep-stat-outstanding').textContent = money(r.outstandingTotal);

  // Status breakdown: the six visit statuses + the walk-in / appointment split.
  const body = document.getElementById('rep-status-body');
  body.innerHTML = '';
  const rows = [
    [t('statusBooked'), r.visitsByStatus.booked],
    [t('statusWaiting'), r.visitsByStatus.waiting],
    [t('statusInConsult'), r.visitsByStatus.inConsult],
    [t('statusDone'), r.visitsByStatus.done],
    [t('statusNoShow'), r.visitsByStatus.noShow],
    [t('statusCancelled'), r.visitsByStatus.cancelled],
    [t('typeAppointment'), r.appointments],
    [t('typeWalkIn'), r.walkIns]
  ];
  rows.forEach(([label, value]) => {
    const tr = document.createElement('tr');
    const name = document.createElement('td');
    name.textContent = label;
    const count = document.createElement('td');
    count.innerHTML = '<span class="num"></span>';
    count.querySelector('.num').textContent = value;
    tr.appendChild(name);
    tr.appendChild(count);
    body.appendChild(tr);
  });

  // Month mode: per-day breakdown card (hidden in day mode).
  const daysCard = document.getElementById('rep-days-card');
  const daysBody = document.getElementById('rep-days-body');
  daysBody.innerHTML = '';
  daysCard.classList.toggle('hidden', !isMonth);
  if (isMonth && Array.isArray(r.days)) {
    r.days.forEach(d => {
      const tr = document.createElement('tr');
      const numCell = (val) => {
        const td = document.createElement('td');
        td.innerHTML = '<span class="num"></span>';
        td.querySelector('.num').textContent = val;
        return td;
      };
      tr.appendChild(numCell(d.date));
      tr.appendChild(numCell(d.visitsTotal));
      tr.appendChild(numCell(d.doneCount));
      tr.appendChild(numCell(d.noShowCount));
      tr.appendChild(numCell(d.paidTotal));
      daysBody.appendChild(tr);
    });
  }
}

function shiftRepPeriod(delta) {
  if (state.repMode === 'month') {
    const cur = repPeriod().month.split('-');
    const d = new Date(parseInt(cur[0], 10), parseInt(cur[1], 10) - 1 + delta, 1);
    state.repMonth = d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0');
  } else {
    const d = new Date(repPeriod().date + 'T00:00:00');
    d.setDate(d.getDate() + delta);
    state.repDate = isoDate(d);
  }
  loadReports();
}
document.getElementById('rep-mode-day').addEventListener('change', () => {
  state.repMode = 'day'; loadReports();
});
document.getElementById('rep-mode-month').addEventListener('change', () => {
  state.repMode = 'month'; loadReports();
});
document.getElementById('rep-prev').addEventListener('click', () => shiftRepPeriod(-1));
document.getElementById('rep-next').addEventListener('click', () => shiftRepPeriod(1));
document.getElementById('rep-today').addEventListener('click', () => {
  state.repDate = isoDate(new Date());
  state.repMonth = repMonthNow();
  loadReports();
});
document.getElementById('rep-refresh').addEventListener('click', loadReports);
document.getElementById('rep-date').addEventListener('change', (e) => {
  if (e.target.value) { state.repDate = e.target.value; loadReports(); }
});
document.getElementById('rep-month').addEventListener('change', (e) => {
  if (e.target.value) { state.repMonth = e.target.value; loadReports(); }
});

boot();

/* ---------- Item 8: backups (local + encrypted export/import, doctor only) ---------- */
function formatBytes(bytes) {
  if (bytes == null) return '—';
  if (bytes < 1024) return bytes + ' B';
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
  return (bytes / (1024 * 1024)).toFixed(2) + ' MB';
}

function backupMsg(text, ok) {
  const el = document.getElementById('backup-msg');
  el.textContent = text || '';
  el.className = 'attach-msg ' + (ok ? 'ok' : 'err');
}

async function loadBackups() {
  const res = await api('/api/admin/backup/list');
  if (!res.ok) return;
  const data = res.body;
  document.getElementById('backup-pending-banner')
    .classList.toggle('hidden', !data.pendingRestore);

  const rows = Array.isArray(data.backups) ? data.backups : [];
  const localExisting = rows.filter(b =>
    (b.kind === 'AUTO' || b.kind === 'MANUAL') && b.fileExists);
  document.getElementById('bk-stat-count').textContent = localExisting.length;
  document.getElementById('bk-stat-last').textContent = rows.length
    ? (rows[0].createdAt || '').replace('T', ' ').substring(0, 16) : '—';
  const totalBytes = localExisting.reduce((sum, b) => sum + (b.sizeBytes || 0), 0);
  document.getElementById('bk-stat-size').textContent = formatBytes(totalBytes);

  const body = document.getElementById('backups-body');
  body.innerHTML = '';
  document.getElementById('backups-empty').classList.toggle('hidden', rows.length > 0);
  rows.forEach(b => {
    const tr = document.createElement('tr');
    const numCell = (val) => {
      const td = document.createElement('td');
      td.innerHTML = '<span class="num"></span>';
      td.querySelector('.num').textContent = val;
      return td;
    };
    tr.appendChild(numCell((b.createdAt || '').replace('T', ' ').substring(0, 16)));
    const kind = document.createElement('td');
    const kindBadge = document.createElement('span');
    kindBadge.className = 'badge ' + (b.kind === 'EXPORT' || b.kind === 'IMPORT'
      ? 'badge-bronze' : 'badge-role');
    kindBadge.textContent = t('backupKind' + b.kind);
    kind.appendChild(kindBadge);
    tr.appendChild(kind);
    tr.appendChild(numCell(formatBytes(b.sizeBytes)));
    const enc = document.createElement('td');
    const encBadge = document.createElement('span');
    encBadge.className = 'badge ' + (b.encrypted ? 'badge-on' : 'badge-muted');
    encBadge.textContent = b.encrypted ? t('backupEncrypted') : t('backupPlain');
    enc.appendChild(encBadge);
    tr.appendChild(enc);
    const file = document.createElement('td');
    if (b.kind === 'EXPORT' || b.kind === 'IMPORT') {
      file.innerHTML = '<span class="backup-file-missing"></span>';
      file.querySelector('span').textContent = b.filePath + ' — ' + t('backupNotStored');
    } else if (b.fileExists) {
      file.innerHTML = '<span class="num"></span>';
      file.querySelector('.num').textContent = b.filePath;
    } else {
      file.innerHTML = '<span class="backup-file-missing"></span>';
      file.querySelector('span').textContent = b.filePath + ' — ' + t('backupPruned');
    }
    tr.appendChild(file);
    const act = document.createElement('td');
    const wrap = document.createElement('div');
    wrap.className = 'row-actions';
    if ((b.kind === 'AUTO' || b.kind === 'MANUAL') && b.fileExists) {
      wrap.appendChild(visitActionButton(t('backupDownload'), 'btn-ghost',
        () => downloadBackup(b.id)));
    }
    wrap.appendChild(visitActionButton(t('delete'), 'btn-danger-ghost',
      () => deleteBackup(b.id)));
    act.appendChild(wrap);
    tr.appendChild(act);
    body.appendChild(tr);
  });
}

async function downloadBackup(logId) {
  const res = await fetch('/api/admin/backup/download/' + logId, {
    headers: { 'Authorization': 'Bearer ' + state.token }
  });
  if (!res.ok) { backupMsg(t('genericError'), false); return; }
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  const disposition = res.headers.get('Content-Disposition') || '';
  const match = disposition.match(/filename="([^"]+)"/);
  a.download = match ? match[1] : 'backup.zip';
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 4000);
}

async function deleteBackup(logId) {
  if (!window.confirm(t('confirmDeleteBackup'))) return;
  const res = await api('/api/admin/backup/' + logId, { method: 'DELETE' });
  if (!res.ok) { backupMsg(t('genericError'), false); return; }
  backupMsg(t('backupDeleted'), true);
  loadBackups();
}

document.getElementById('backup-refresh').addEventListener('click', loadBackups);

document.getElementById('backup-now-btn').addEventListener('click', async () => {
  backupMsg('', true);
  const res = await api('/api/admin/backup/now', { method: 'POST' });
  if (!res.ok) { backupMsg(t('genericError'), false); return; }
  backupMsg(t('backupCreated'), true);
  loadBackups();
});

document.getElementById('backup-cancel-restore').addEventListener('click', async () => {
  const res = await api('/api/admin/backup/pending', { method: 'DELETE' });
  if (!res.ok) { backupMsg(t('genericError'), false); return; }
  backupMsg(t('restoreCancelled'), true);
  loadBackups();
});

/* ----- Encrypted export modal ----- */
const backupExportModal = document.getElementById('backup-export-modal');
document.getElementById('backup-export-btn').addEventListener('click', () => {
  document.getElementById('bk-export-password').value = '';
  document.getElementById('bk-export-password2').value = '';
  hideError(document.getElementById('backup-export-error'));
  backupExportModal.classList.remove('hidden');
});
document.getElementById('backup-export-close').addEventListener('click',
  () => backupExportModal.classList.add('hidden'));
document.getElementById('backup-export-cancel').addEventListener('click',
  () => backupExportModal.classList.add('hidden'));

document.getElementById('backup-export-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('backup-export-error'); hideError(err);
  const password = document.getElementById('bk-export-password').value;
  const confirm = document.getElementById('bk-export-password2').value;
  if (password.length < 8) { showError(err, t('passwordTooShort')); return; }
  if (password !== confirm) { showError(err, t('passwordsMismatch')); return; }
  const res = await fetch('/api/admin/backup/export', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Authorization': 'Bearer ' + state.token
    },
    body: JSON.stringify({ password })
  });
  if (!res.ok) {
    let code = null;
    try { code = (await res.json()).error; } catch (e2) { /* not JSON */ }
    showError(err, code === 'PASSWORD_TOO_SHORT' ? t('passwordTooShort') : t('genericError'));
    return;
  }
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  const disposition = res.headers.get('Content-Disposition') || '';
  const match = disposition.match(/filename="([^"]+)"/);
  a.download = match ? match[1] : 'clinicpro-backup.clinicbak';
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 4000);
  backupExportModal.classList.add('hidden');
  backupMsg(t('exportDone'), true);
  loadBackups();
});

/* ----- Import / restore modal ----- */
const backupImportModal = document.getElementById('backup-import-modal');
document.getElementById('backup-import-btn').addEventListener('click', () => {
  document.getElementById('bk-import-file').value = '';
  document.getElementById('bk-import-password').value = '';
  const confirmBox = document.getElementById('bk-import-confirm');
  confirmBox.checked = false;
  document.getElementById('bk-import-submit').disabled = true;
  hideError(document.getElementById('backup-import-error'));
  backupImportModal.classList.remove('hidden');
});
document.getElementById('backup-import-close').addEventListener('click',
  () => backupImportModal.classList.add('hidden'));
document.getElementById('backup-import-cancel').addEventListener('click',
  () => backupImportModal.classList.add('hidden'));
document.getElementById('bk-import-confirm').addEventListener('change', (e) => {
  document.getElementById('bk-import-submit').disabled = !e.target.checked;
});

document.getElementById('backup-import-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('backup-import-error'); hideError(err);
  const fileInput = document.getElementById('bk-import-file');
  if (!fileInput.files || !fileInput.files.length) { showError(err, t('genericError')); return; }
  const formData = new FormData();
  formData.append('file', fileInput.files[0]);
  formData.append('password', document.getElementById('bk-import-password').value);
  const res = await fetch('/api/admin/backup/import', {
    method: 'POST',
    headers: { 'Authorization': 'Bearer ' + state.token },
    body: formData
  });
  if (!res.ok) {
    let code = null;
    try { code = (await res.json()).error; } catch (e2) { /* not JSON */ }
    showError(err, code === 'DECRYPT_FAILED' ? t('importDecryptFailed')
      : code === 'INVALID_ARCHIVE' ? t('importInvalid')
      : code === 'RESTORE_ALREADY_PENDING' ? t('importPendingExists')
      : code === 'PASSWORD_TOO_SHORT' ? t('passwordTooShort')
      : t('genericError'));
    return;
  }
  backupImportModal.classList.add('hidden');
  backupMsg(t('importStaged'), true);
  loadBackups();
});

/* ----- Specialty sheets (Phase 4, Item S1: definitions + the doctor's field editor) -----
   Management is DOCTOR-only and SPECIALTIES-gated — the API enforces both;
   this gating is cosmetic. Definitions only: no patient data lives here,
   filling a sheet against a consultation is Item S2. */

function specialtiesModuleOn() {
  return state.modules.some(m => m.moduleCode === 'SPECIALTIES' && m.enabled);
}

const SHEET_FIELD_TYPES = ['TEXT', 'NUMBER', 'TEXTAREA', 'SELECT', 'CHECKBOX', 'DATE'];
const FIELD_TYPE_KEYS = {
  TEXT: 'ftText', NUMBER: 'ftNumber', TEXTAREA: 'ftTextarea',
  SELECT: 'ftSelect', CHECKBOX: 'ftCheckbox', DATE: 'ftDate'
};
function fieldTypeLabel(type) { return t(FIELD_TYPE_KEYS[type] || 'ftText'); }

function sheetName(sheet) { return state.lang === 'fr' ? sheet.nameFr : sheet.nameAr; }

async function loadSheets() {
  hideError(document.getElementById('sheets-msg'));
  if (!state.modules.length) {
    const mods = await api('/api/modules');
    if (mods.ok) state.modules = mods.body;
  }
  const navSheets = document.getElementById('nav-sheets');
  if (navSheets) navSheets.classList.toggle('hidden',
    !(specialtiesModuleOn() && state.user && state.user.role === 'DOCTOR'));
  const res = await api('/api/specialties/sheets');
  if (!res.ok) {
    state.sheetsList = [];
    renderSheetsList();
    closeSheetEditor();
    return;
  }
  state.sheetsList = res.body;
  renderSheetsList();
  if (state.selectedSheetId) {
    const sheet = state.sheetsList.find(s => s.id === state.selectedSheetId);
    if (sheet) renderSheetEditor(sheet);
    else closeSheetEditor();
  }
}

function renderSheetsList() {
  const container = document.getElementById('sheets-list');
  container.innerHTML = '';
  (state.sheetsList || []).forEach(sheet => {
    const row = document.createElement('div');
    row.className = 'module-row sheet-row' + (sheet.id === state.selectedSheetId ? ' selected' : '');
    const name = document.createElement('div');
    name.innerHTML = '<div class="module-name"></div><div class="module-code"></div>';
    name.querySelector('.module-name').textContent = sheetName(sheet);
    name.querySelector('.module-code').textContent =
      sheet.code + ' · ' + t('fieldsCount') + ' : ' + sheet.fieldCount;
    row.appendChild(name);
    const spacer = document.createElement('div'); spacer.className = 'spacer'; row.appendChild(spacer);
    const kind = document.createElement('span');
    kind.className = 'badge badge-off';
    kind.textContent = sheet.builtin ? t('sheetBuiltin') : t('sheetCustom');
    row.appendChild(kind);
    const badge = document.createElement('span');
    badge.className = 'badge ' + (sheet.active ? 'badge-on' : 'badge-off');
    badge.textContent = sheet.active ? t('enabled') : t('disabled');
    row.appendChild(badge);
    row.addEventListener('click', () => selectSheet(sheet.id));
    container.appendChild(row);
  });
}

function selectSheet(sheetId) {
  state.selectedSheetId = sheetId;
  resetFieldForm();
  renderSheetsList();
  const sheet = (state.sheetsList || []).find(s => s.id === sheetId);
  if (sheet) renderSheetEditor(sheet);
}

function closeSheetEditor() {
  state.selectedSheetId = null;
  resetFieldForm();
  document.getElementById('sheet-editor-card').classList.add('hidden');
}

function selectedSheet() {
  return (state.sheetsList || []).find(s => s.id === state.selectedSheetId) || null;
}

function renderSheetEditor(sheet) {
  document.getElementById('sheet-editor-card').classList.remove('hidden');
  document.getElementById('sheet-editor-title').textContent = sheetName(sheet);
  document.getElementById('sheet-editor-code').textContent = sheet.code;
  document.getElementById('sheet-edit-name-ar').value = sheet.nameAr;
  document.getElementById('sheet-edit-name-fr').value = sheet.nameFr;
  document.getElementById('sheet-edit-active').checked = sheet.active;
  document.getElementById('sheet-delete-btn').classList.toggle('hidden', sheet.builtin);
  hideError(document.getElementById('sheet-edit-error'));
  document.getElementById('sheet-edit-msg').textContent = '';
  fillFieldTypeOptions();
  renderSheetFields(sheet);
}

function renderSheetFields(sheet) {
  const body = document.getElementById('sheet-fields-body');
  body.innerHTML = '';
  document.getElementById('sheet-fields-empty').classList.toggle('hidden', sheet.fields.length > 0);
  sheet.fields.forEach((field, idx) => {
    const tr = document.createElement('tr');
    const cells = [
      field.key,
      field.labelAr,
      field.labelFr,
      fieldTypeLabel(field.type),
      field.options ? field.options.map(o => o.value).join(', ') : '—',
      field.unit || '—',
      field.required ? '✓' : '—'
    ];
    cells.forEach((val, i) => {
      const td = document.createElement('td');
      if (i === 0) td.className = 'field-key-cell';
      if (i === 4) td.dir = 'ltr';
      td.textContent = val;
      tr.appendChild(td);
    });
    const actions = document.createElement('td');
    const mkBtn = (label, fn, disabled) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'btn btn-ghost btn-sm';
      btn.textContent = label;
      btn.disabled = !!disabled;
      btn.addEventListener('click', fn);
      actions.appendChild(btn);
      actions.appendChild(document.createTextNode(' '));
    };
    mkBtn('↑', () => moveSheetField(sheet, idx, -1), idx === 0);
    mkBtn('↓', () => moveSheetField(sheet, idx, 1), idx === sheet.fields.length - 1);
    mkBtn(t('edit'), () => startEditField(field));
    mkBtn(t('delete'), () => deleteSheetField(field));
    tr.appendChild(actions);
    body.appendChild(tr);
  });
}

async function moveSheetField(sheet, idx, delta) {
  const ids = sheet.fields.map(f => f.id);
  const swap = ids[idx];
  ids[idx] = ids[idx + delta];
  ids[idx + delta] = swap;
  const res = await api('/api/specialties/sheets/' + sheet.id + '/fields/reorder', {
    method: 'POST', body: JSON.stringify({ fieldIds: ids })
  });
  if (res.ok) loadSheets();
}

async function deleteSheetField(field) {
  if (!window.confirm(t('confirmDeleteField'))) return;
  const res = await api('/api/specialties/fields/' + field.id, { method: 'DELETE' });
  if (res.ok) {
    if (state.editingFieldId === field.id) resetFieldForm();
    loadSheets();
  }
}

/* ----- Field form (add + edit; the key never moves in edit mode) ----- */

function fillFieldTypeOptions() {
  const select = document.getElementById('field-type-input');
  const current = select.value;
  select.innerHTML = '';
  SHEET_FIELD_TYPES.forEach(type => {
    const opt = document.createElement('option');
    opt.value = type;
    opt.textContent = fieldTypeLabel(type);
    select.appendChild(opt);
  });
  if (current && SHEET_FIELD_TYPES.includes(current)) select.value = current;
}

function addOptionRow(value = '', ar = '', fr = '') {
  const rows = document.getElementById('field-options-rows');
  const row = document.createElement('div');
  row.className = 'opt-row';
  const mkInput = (val, placeholder, ltr) => {
    const input = document.createElement('input');
    input.className = 'input';
    input.type = 'text';
    input.maxLength = 128;
    input.value = val;
    input.placeholder = placeholder;
    if (ltr) input.dir = 'ltr';
    return input;
  };
  const v = mkInput(value, t('optionValue'), true); v.dataset.opt = 'value';
  const a = mkInput(ar, t('fieldLabelAr'), false); a.dataset.opt = 'ar';
  const f = mkInput(fr, t('fieldLabelFr'), true); f.dataset.opt = 'fr';
  const del = document.createElement('button');
  del.type = 'button';
  del.className = 'btn btn-danger-ghost btn-sm';
  del.textContent = t('delete');
  del.addEventListener('click', () => row.remove());
  row.appendChild(v); row.appendChild(a); row.appendChild(f); row.appendChild(del);
  rows.appendChild(row);
}

function collectFieldOptions() {
  const options = [];
  document.querySelectorAll('#field-options-rows .opt-row').forEach(row => {
    const value = row.querySelector('[data-opt="value"]').value.trim();
    const ar = row.querySelector('[data-opt="ar"]').value.trim();
    const fr = row.querySelector('[data-opt="fr"]').value.trim();
    if (!value && !ar && !fr) return;
    options.push({ value, ar: ar || value, fr: fr || value });
  });
  return options;
}

function syncOptionsEditor() {
  const isSelect = document.getElementById('field-type-input').value === 'SELECT';
  document.getElementById('field-options-editor').classList.toggle('hidden', !isSelect);
  if (isSelect && !document.querySelectorAll('#field-options-rows .opt-row').length) addOptionRow();
}

function resetFieldForm() {
  state.editingFieldId = null;
  document.getElementById('field-form').reset();
  document.getElementById('field-key-input').disabled = false;
  document.getElementById('field-options-rows').innerHTML = '';
  document.getElementById('field-form-title').textContent = t('addField');
  document.getElementById('field-submit-btn').textContent = t('addField');
  document.getElementById('field-cancel-edit').classList.add('hidden');
  hideError(document.getElementById('field-form-error'));
  document.getElementById('field-form-msg').textContent = '';
  syncOptionsEditor();
}

function startEditField(field) {
  state.editingFieldId = field.id;
  fillFieldTypeOptions();
  document.getElementById('field-key-input').value = field.key;
  document.getElementById('field-key-input').disabled = true;
  document.getElementById('field-label-ar-input').value = field.labelAr;
  document.getElementById('field-label-fr-input').value = field.labelFr;
  document.getElementById('field-type-input').value = field.type;
  document.getElementById('field-unit-input').value = field.unit || '';
  document.getElementById('field-required-input').checked = field.required;
  document.getElementById('field-options-rows').innerHTML = '';
  (field.options || []).forEach(o => addOptionRow(o.value, o.ar, o.fr));
  document.getElementById('field-form-title').textContent = t('editField');
  document.getElementById('field-submit-btn').textContent = t('save');
  document.getElementById('field-cancel-edit').classList.remove('hidden');
  hideError(document.getElementById('field-form-error'));
  syncOptionsEditor();
}

function sheetErrorText(code) {
  return code === 'DUPLICATE_FIELD_KEY' ? t('sheetErrDuplicateKey')
    : code === 'INVALID_FIELD_KEY' ? t('sheetErrInvalidKey')
    : code === 'OPTIONS_REQUIRED' || code === 'INVALID_OPTION' ? t('sheetErrOptions')
    : code === 'FIELD_KEY_IMMUTABLE' ? t('sheetErrKeyImmutable')
    : t('genericError');
}

document.getElementById('sheets-refresh').addEventListener('click', loadSheets);

document.getElementById('sheet-create-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const err = document.getElementById('sheet-create-error');
  hideError(err);
  document.getElementById('sheet-create-msg').textContent = '';
  const res = await api('/api/specialties/sheets', {
    method: 'POST',
    body: JSON.stringify({
      nameAr: document.getElementById('sheet-new-name-ar').value.trim(),
      nameFr: document.getElementById('sheet-new-name-fr').value.trim()
    })
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  document.getElementById('sheet-create-form').reset();
  document.getElementById('sheet-create-msg').textContent = t('savedOk');
  state.selectedSheetId = res.body.id;
  await loadSheets();
});

document.getElementById('sheet-edit-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const sheet = selectedSheet();
  if (!sheet) return;
  const err = document.getElementById('sheet-edit-error');
  hideError(err);
  const res = await api('/api/specialties/sheets/' + sheet.id, {
    method: 'PUT',
    body: JSON.stringify({
      nameAr: document.getElementById('sheet-edit-name-ar').value.trim(),
      nameFr: document.getElementById('sheet-edit-name-fr').value.trim(),
      active: document.getElementById('sheet-edit-active').checked
    })
  });
  if (!res.ok) { showError(err, t('genericError')); return; }
  document.getElementById('sheet-edit-msg').textContent = t('savedOk');
  loadSheets();
});

document.getElementById('sheet-delete-btn').addEventListener('click', async () => {
  const sheet = selectedSheet();
  if (!sheet || sheet.builtin) return;
  if (!window.confirm(t('confirmDeleteSheet'))) return;
  const res = await api('/api/specialties/sheets/' + sheet.id, { method: 'DELETE' });
  if (res.ok) {
    closeSheetEditor();
    renderSheetsList();
    loadSheets();
  }
});

document.getElementById('field-type-input').addEventListener('change', syncOptionsEditor);
document.getElementById('field-option-add').addEventListener('click', () => addOptionRow());
document.getElementById('field-cancel-edit').addEventListener('click', resetFieldForm);

document.getElementById('field-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const sheet = selectedSheet();
  if (!sheet) return;
  const err = document.getElementById('field-form-error');
  hideError(err);
  document.getElementById('field-form-msg').textContent = '';
  const type = document.getElementById('field-type-input').value;
  const payload = {
    key: document.getElementById('field-key-input').value.trim(),
    labelAr: document.getElementById('field-label-ar-input').value.trim(),
    labelFr: document.getElementById('field-label-fr-input').value.trim(),
    type,
    options: type === 'SELECT' ? collectFieldOptions() : null,
    unit: document.getElementById('field-unit-input').value.trim() || null,
    required: document.getElementById('field-required-input').checked
  };
  const res = state.editingFieldId
    ? await api('/api/specialties/fields/' + state.editingFieldId, {
        method: 'PUT', body: JSON.stringify(payload)
      })
    : await api('/api/specialties/sheets/' + sheet.id + '/fields', {
        method: 'POST', body: JSON.stringify(payload)
      });
  if (!res.ok) {
    showError(err, sheetErrorText(res.body && res.body.error));
    return;
  }
  resetFieldForm();
  document.getElementById('field-form-msg').textContent = t('savedOk');
  loadSheets();
});

/* ----- Specialty sheets FILLING (Phase 4, Item S2) -----
   A filled sheet is consultation content: DOCTOR-only behind the
   SPECIALTIES gate — the API enforces both; this gating is cosmetic.
   Everything rendered here comes from the entry's fill-time SNAPSHOT
   (labels, options, units), never from the live definition, so a later
   definition edit cannot rewrite what the history shows. */

function sheetEntryName(entry) { return state.lang === 'fr' ? entry.sheetNameFr : entry.sheetNameAr; }

function sheetFieldLabel(field) { return state.lang === 'fr' ? field.labelFr : field.labelAr; }

function sheetValueDisplay(v) {
  if (v.value == null || v.value === '') return '—';
  if (v.type === 'SELECT') {
    return (state.lang === 'fr' ? v.valueLabelFr : v.valueLabelAr) || v.value;
  }
  if (v.type === 'CHECKBOX') return v.value === 'true' ? t('yesVal') : t('noVal');
  return v.unit ? v.value + ' ' + v.unit : v.value;
}

/** One filled sheet as a read-only block; with actions when readonly is false (consultation panel). */
function renderSheetBlock(entry, readonly) {
  const block = document.createElement('div');
  block.className = 'sheet-block';
  const head = document.createElement('div');
  head.className = 'sheet-block-head';
  const title = document.createElement('span');
  title.className = 'sheet-block-title';
  title.textContent = sheetEntryName(entry);
  head.appendChild(title);
  if (!readonly) {
    const actions = document.createElement('div');
    actions.className = 'sheet-block-actions';
    const editBtn = document.createElement('button');
    editBtn.type = 'button'; editBtn.className = 'btn btn-ghost btn-sm';
    editBtn.textContent = t('edit');
    editBtn.addEventListener('click', () => startEditFilledSheet(entry));
    const delBtn = document.createElement('button');
    delBtn.type = 'button'; delBtn.className = 'btn btn-danger-ghost btn-sm';
    delBtn.textContent = t('delete');
    delBtn.addEventListener('click', () => deleteFilledSheet(entry));
    actions.appendChild(editBtn); actions.appendChild(delBtn);
    head.appendChild(actions);
  }
  block.appendChild(head);
  const grid = document.createElement('div');
  grid.className = 'sheet-values';
  entry.values.forEach(v => {
    const row = document.createElement('div');
    row.className = 'sheet-value-row';
    const lab = document.createElement('span');
    lab.className = 'sheet-value-label';
    lab.textContent = sheetFieldLabel(v) + (v.required ? ' *' : '');
    const val = document.createElement('span');
    val.className = 'sheet-value-text';
    val.textContent = sheetValueDisplay(v);
    row.appendChild(lab); row.appendChild(val);
    grid.appendChild(row);
  });
  block.appendChild(grid);
  return block;
}

/* ----- Consultation panel ----- */

async function loadConsultSheets() {
  const section = document.getElementById('consult-sheets-section');
  state.consultSheets = [];
  state.sheetForm = null;
  document.getElementById('consult-sheet-form-card').classList.add('hidden');
  document.getElementById('consult-sheets-saved').classList.add('hidden');
  if (!isDoctorUser()) {
    // Granted staff: filled blocks READ-ONLY — no definitions fetch (the
    // editor API is the doctor's alone), no picker, no form. No grant or
    // module off → the entries fetch refuses and the section stays hidden.
    state.sheetDefs = null;
    if (state.consultId) {
      const res = await api('/api/consultations/' + state.consultId + '/sheets');
      if (res.ok && Array.isArray(res.body) && res.body.length) {
        state.consultSheets = res.body;
        section.classList.remove('hidden');
        const list = document.getElementById('consult-sheets-list');
        list.innerHTML = '';
        state.consultSheets.forEach(entry => list.appendChild(renderSheetBlock(entry, true)));
        document.querySelector('#consult-sheets-section .sheet-add-row').classList.add('hidden');
        document.getElementById('consult-sheets-note').classList.add('hidden');
        return;
      }
    }
    section.classList.add('hidden');
    return;
  }
  document.querySelector('#consult-sheets-section .sheet-add-row').classList.remove('hidden');
  const defs = await api('/api/specialties/sheets');
  if (!defs.ok || !Array.isArray(defs.body)) {
    // Module off (or not the doctor): the whole section stays hidden, silently.
    state.sheetDefs = null;
    section.classList.add('hidden');
    return;
  }
  state.sheetDefs = defs.body;
  section.classList.remove('hidden');
  if (state.consultId) {
    const res = await api('/api/consultations/' + state.consultId + '/sheets');
    if (res.ok && Array.isArray(res.body)) state.consultSheets = res.body;
  }
  renderConsultSheets();
}

function renderConsultSheets() {
  const list = document.getElementById('consult-sheets-list');
  list.innerHTML = '';
  (state.consultSheets || []).forEach(entry => list.appendChild(renderSheetBlock(entry, false)));
  const picker = document.getElementById('consult-sheet-picker');
  picker.innerHTML = '';
  const attached = new Set((state.consultSheets || []).map(e => e.sheetId));
  const available = (state.sheetDefs || []).filter(s => s.active && !attached.has(s.id));
  available.forEach(s => {
    const opt = document.createElement('option');
    opt.value = s.id;
    opt.textContent = sheetName(s);
    picker.appendChild(opt);
  });
  document.getElementById('consult-sheet-add-btn').disabled = available.length === 0;
  const note = document.getElementById('consult-sheets-note');
  note.classList.toggle('hidden', available.length > 0);
  if (available.length === 0) note.textContent = t('noSheetToAdd');
}

/** Renders the fill/edit form. fields = definition fields (create) or snapshot values (edit). */
function openSheetForm(fields, initial, title) {
  const wrap = document.getElementById('consult-sheet-form-fields');
  wrap.innerHTML = '';
  document.getElementById('consult-sheet-form-title').textContent = title;
  hideError(document.getElementById('consult-sheet-form-error'));
  fields.forEach(f => {
    const label = document.createElement('label');
    label.className = 'field';
    const span = document.createElement('span');
    span.textContent = sheetFieldLabel(f) + (f.required ? ' *' : '') + (f.unit ? ' (' + f.unit + ')' : '');
    label.appendChild(span);
    const val = initial ? initial[f.key] : null;
    let input;
    if (f.type === 'TEXTAREA') {
      input = document.createElement('textarea');
      input.className = 'input textarea'; input.rows = 2;
      if (val) input.value = val;
    } else if (f.type === 'SELECT') {
      input = document.createElement('select');
      input.className = 'input';
      const empty = document.createElement('option');
      empty.value = ''; empty.textContent = '—';
      input.appendChild(empty);
      (f.options || []).forEach(o => {
        const opt = document.createElement('option');
        opt.value = o.value;
        opt.textContent = state.lang === 'fr' ? o.fr : o.ar;
        input.appendChild(opt);
      });
      if (val) input.value = val;
    } else if (f.type === 'CHECKBOX') {
      label.className = 'field check-field';
      input = document.createElement('input');
      input.type = 'checkbox';
      input.checked = val === 'true';
    } else {
      input = document.createElement('input');
      input.className = 'input';
      input.type = f.type === 'NUMBER' ? 'number' : f.type === 'DATE' ? 'date' : 'text';
      if (f.type === 'NUMBER') input.step = 'any';
      if (f.type === 'NUMBER' || f.type === 'DATE') input.dir = 'ltr';
      if (val) input.value = val;
    }
    input.dataset.fieldKey = f.key;
    input.dataset.fieldType = f.type;
    label.appendChild(input);
    wrap.appendChild(label);
  });
  document.getElementById('consult-sheet-form-card').classList.remove('hidden');
  document.getElementById('consult-sheet-form-card').scrollIntoView({ block: 'nearest' });
}

function collectSheetFormValues() {
  const values = {};
  document.querySelectorAll('#consult-sheet-form-fields [data-field-key]').forEach(input => {
    if (input.dataset.fieldType === 'CHECKBOX') {
      values[input.dataset.fieldKey] = input.checked;
    } else {
      const v = input.value.trim();
      if (v !== '') values[input.dataset.fieldKey] = v;
    }
  });
  return values;
}

function sheetFillErrorText(code, key) {
  const base = code === 'REQUIRED_FIELD' ? t('sheetFillErrRequired')
    : code === 'INVALID_NUMBER' ? t('sheetFillErrNumber')
    : code === 'INVALID_DATE' ? t('sheetFillErrDate')
    : code === 'INVALID_OPTION' ? t('sheetFillErrOption')
    : code === 'INVALID_CHECKBOX' ? t('sheetFillErrCheckbox')
    : code === 'SHEET_ALREADY_ATTACHED' ? t('sheetFillErrAttached')
    : code === 'SHEET_INACTIVE' ? t('sheetFillErrInactive')
    : t('genericError');
  if (!key) return base;
  const input = document.querySelector(
    '#consult-sheet-form-fields [data-field-key="' + key + '"]');
  const lab = input && input.closest('.field')
    ? input.closest('.field').querySelector('span').textContent : key;
  return base + ' : ' + lab;
}

document.getElementById('consult-sheet-add-btn').addEventListener('click', () => {
  const picker = document.getElementById('consult-sheet-picker');
  const def = (state.sheetDefs || []).find(s => s.id === Number(picker.value));
  if (!def) return;
  state.sheetForm = { mode: 'create', sheetId: def.id };
  openSheetForm(def.fields, null, sheetName(def));
});

function startEditFilledSheet(entry) {
  state.sheetForm = { mode: 'edit', entryId: entry.id };
  const initial = {};
  entry.values.forEach(v => { initial[v.key] = v.value; });
  openSheetForm(entry.values, initial, sheetEntryName(entry));
}

async function deleteFilledSheet(entry) {
  if (!window.confirm(t('confirmDeleteFilled'))) return;
  const res = await api('/api/consultations/' + state.consultId + '/sheets/' + entry.id,
    { method: 'DELETE' });
  if (res.ok) loadConsultSheets();
}

document.getElementById('consult-sheet-form-cancel').addEventListener('click', () => {
  state.sheetForm = null;
  document.getElementById('consult-sheet-form-card').classList.add('hidden');
});

document.getElementById('consult-sheet-form-save').addEventListener('click', async () => {
  const err = document.getElementById('consult-sheet-form-error');
  hideError(err);
  if (!state.sheetForm) return;
  const values = collectSheetFormValues();
  let res;
  if (state.sheetForm.mode === 'create') {
    // A filled sheet hangs off a consultation row — save the sheet first if needed.
    if (!await ensureConsultation()) { showError(err, t('genericError')); return; }
    res = await api('/api/consultations/' + state.consultId + '/sheets', {
      method: 'POST',
      body: JSON.stringify({ sheetId: state.sheetForm.sheetId, values })
    });
  } else {
    res = await api('/api/consultations/' + state.consultId + '/sheets/' + state.sheetForm.entryId, {
      method: 'PUT',
      body: JSON.stringify({ values })
    });
  }
  if (!res.ok) {
    showError(err, sheetFillErrorText(res.body && res.body.error, res.body && res.body.key));
    return;
  }
  state.sheetForm = null;
  document.getElementById('consult-sheet-form-card').classList.add('hidden');
  await loadConsultSheets();
  const saved = document.getElementById('consult-sheets-saved');
  saved.textContent = '✓ ' + t('filledSheetSaved');
  saved.classList.remove('hidden');
});

/* ----- Patient history (doctor's view) ----- */

async function loadHistorySheets(container, visitId) {
  const sheet = await api('/api/visits/' + visitId + '/consultation');
  if (!sheet.ok || !sheet.body || !sheet.body.id) return;
  const res = await api('/api/consultations/' + sheet.body.id + '/sheets');
  if (!res.ok || !Array.isArray(res.body)) return; // module off → silent, no section
  res.body.forEach(entry => container.appendChild(renderSheetBlock(entry, true)));
}

/* ----- Consultation print (Phase 4, Item S3) -----
   FRONTEND-ONLY: the printable document is rendered here, in the UI's
   current language, from the same doctor-only GET endpoints the screens
   use (clinic settings, the consultation, the filled specialty sheets).
   The header mirrors the prescription's CLASSIC header (clinic name,
   doctor, specialty, contact line — plus the working hours and the
   uploaded logo when one is set). The document is assembled field by
   field from NAMED properties only: the patient's private doctor notes
   are never read by this code, so they can never reach the paper.
   Filled sheets render from their fill-time SNAPSHOTS (labels, option
   labels, units), exactly like the on-screen history blocks; blank
   sheet values print as «—», blank consultation sections are omitted. */

function printEsc(value) {
  return String(value == null ? '' : value)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

async function buildConsultationPrintHtml() {
  const lang = state.lang === 'fr' ? 'fr' : 'ar';
  const settingsRes = await api('/api/admin/settings');
  const s = settingsRes.ok && settingsRes.body ? settingsRes.body : {};
  const patient = state.consultPatient || {};
  const consRes = await api('/api/visits/' + state.consultVisitId + '/consultation');
  const c = consRes.ok && consRes.body ? consRes.body : {};
  let entries = [];
  if (state.consultId) {
    const sheetsRes = await api('/api/consultations/' + state.consultId + '/sheets');
    if (sheetsRes.ok && Array.isArray(sheetsRes.body)) entries = sheetsRes.body;
    // Module off (403) or no sheets: the general consultation still prints.
  }
  let logoDataUrl = null;
  if (s.clinicLogo) {
    try {
      const lr = await fetch('/api/branding/logo', {
        headers: { 'Authorization': 'Bearer ' + state.token }
      });
      if (lr.ok) {
        const blob = await lr.blob();
        logoDataUrl = await new Promise(resolve => {
          const reader = new FileReader();
          reader.onload = () => resolve(reader.result);
          reader.onerror = () => resolve(null);
          reader.readAsDataURL(blob);
        });
      }
    } catch (e) { logoDataUrl = null; }
  }

  const base = window.location.origin;
  const meta = state.consultMeta || {};
  const now = new Date();
  const pad = (n) => String(n).padStart(2, '0');
  const printedAt = pad(now.getDate()) + '/' + pad(now.getMonth() + 1) + '/' + now.getFullYear()
    + ' ' + pad(now.getHours()) + ':' + pad(now.getMinutes());
  const age = ageOf(patient.birthDate);
  const h = [];
  h.push('<!DOCTYPE html>');
  h.push('<html lang="' + lang + '" dir="' + (lang === 'fr' ? 'ltr' : 'rtl') + '">');
  h.push('<head><meta charset="UTF-8">');
  h.push('<title>' + printEsc(t('consultSheet')) + '</title>');
  h.push('<style>');
  h.push("@font-face { font-family: 'Almarai'; src: url('" + base + "/fonts/Almarai-Regular.ttf') format('truetype'); font-weight: 400; }");
  h.push("@font-face { font-family: 'Almarai'; src: url('" + base + "/fonts/Almarai-Bold.ttf') format('truetype'); font-weight: 700; }");
  h.push('@page { size: A4 portrait; margin: 14mm; }');
  h.push('* { box-sizing: border-box; margin: 0; padding: 0; }');
  h.push("body { font-family: 'Almarai', sans-serif; color: #0F172A; font-size: 14px; line-height: 1.6; }");
  h.push('.ltr { direction: ltr; unicode-bidi: isolate; }');
  h.push('header { text-align: center; border-bottom: 2px solid #1D4ED8; padding-bottom: 8px; margin-bottom: 10px; }');
  h.push('.logo { max-height: 64px; max-width: 220px; margin-bottom: 4px; }');
  h.push('.clinic-name { font-size: 1.55em; font-weight: 700; color: #1D4ED8; }');
  h.push('.doctor-name { font-size: 1.12em; font-weight: 700; }');
  h.push('.specialty { color: #B45309; font-weight: 700; font-size: .95em; }');
  h.push('.contact { color: #64748B; font-size: .9em; }');
  h.push('h1.title { text-align: center; font-size: 1.3em; font-weight: 700; margin: 8px 0 10px; }');
  h.push('.patient-box { border: 1px solid #E2E8F0; border-radius: 10px; padding: 8px 12px; margin-bottom: 12px; display: flex; flex-wrap: wrap; gap: 4px 22px; }');
  h.push('.patient-box .lbl { color: #64748B; font-size: .88em; }');
  h.push('.patient-box .val { font-weight: 700; }');
  h.push('.section { margin-bottom: 10px; }');
  h.push('.section .lbl { color: #64748B; font-size: .88em; font-weight: 700; }');
  h.push('.section .val { white-space: pre-wrap; }');
  h.push('.vitals { display: flex; flex-wrap: wrap; gap: 4px 22px; margin-bottom: 10px; }');
  h.push('.vitals .lbl { color: #64748B; font-size: .88em; }');
  h.push('.vitals .val { font-weight: 700; }');
  h.push('h2.sheet-title { font-size: 1.05em; font-weight: 700; color: #B45309; margin: 14px 0 6px; }');
  h.push('table.sheet { width: 100%; border-collapse: collapse; margin-bottom: 8px; }');
  h.push('table.sheet td { border: 1px solid #E2E8F0; padding: 5px 10px; vertical-align: top; }');
  h.push('table.sheet td.lab { color: #64748B; font-size: .92em; width: 38%; }');
  h.push('table.sheet td.val { font-weight: 700; }');
  h.push('footer { margin-top: 18px; text-align: center; color: #64748B; font-size: .85em; border-top: 1px solid #E2E8F0; padding-top: 8px; }');
  h.push('.toolbar { text-align: center; margin-bottom: 14px; }');
  h.push('.toolbar button { font-family: inherit; font-size: 14px; font-weight: 700; background: #1D4ED8; color: #fff; border: none; border-radius: 10px; padding: 10px 22px; cursor: pointer; }');
  h.push('@media print { .toolbar { display: none; } }');
  h.push('</style></head><body>');
  h.push('<div class="toolbar"><button type="button" onclick="window.print()">طباعة — Imprimer</button></div>');

  // Clinic header — only the lines that are actually filled in.
  h.push('<header>');
  if (logoDataUrl) h.push('<img class="logo" src="' + logoDataUrl + '" alt="">');
  if (s.clinicName) h.push('<div class="clinic-name">' + printEsc(s.clinicName) + '</div>');
  if (s.doctorName) h.push('<div class="doctor-name">' + printEsc(s.doctorName) + '</div>');
  if (s.specialty) h.push('<div class="specialty">' + printEsc(s.specialty) + '</div>');
  const contact = [s.phone, s.address].filter(Boolean);
  if (contact.length) h.push('<div class="contact">' + printEsc(contact.join(' · ')) + '</div>');
  if (s.clinicHours) {
    h.push('<div class="contact">' + printEsc(t('clinicHours')) + ' : ' + printEsc(s.clinicHours) + '</div>');
  }
  h.push('</header>');

  h.push('<h1 class="title">' + printEsc(t('consultSheet')) + '</h1>');

  // Patient + visit block.
  const field = (labelKey, value) => {
    if (value == null || value === '') return;
    h.push('<span><span class="lbl">' + printEsc(t(labelKey)) + ' :</span> <span class="val">'
      + printEsc(value) + '</span></span>');
  };
  h.push('<div class="patient-box">');
  field('patient', ((patient.lastName || '') + ' ' + (patient.firstName || '')).trim());
  field('fileNo', patient.fileNo != null ? String(patient.fileNo) : null);
  field('birthDate', patient.birthDate);
  field('age', age != null ? age + ' ' + t('years') : null);
  field('phone', patient.phone);
  field('visitDate', meta.visitDate);
  field('reason', meta.reason);
  h.push('</div>');

  // The general consultation sheet — same field names as the screen form.
  const section = (labelKey, value) => {
    if (value == null || String(value).trim() === '') return;
    h.push('<div class="section"><div class="lbl">' + printEsc(t(labelKey)) + '</div>'
      + '<div class="val">' + printEsc(value) + '</div></div>');
  };
  section('complaint', c.complaint);
  section('clinicalExam', c.examination);
  section('diagnosis', c.diagnosis);
  section('treatmentPlan', c.plan);
  const vitals = [
    ['temperature', c.temperature], ['bloodPressure', c.bloodPressure],
    ['pulse', c.pulse], ['weight', c.weight], ['height', c.height]
  ].filter(([, v]) => v != null && String(v).trim() !== '');
  if (vitals.length) {
    h.push('<div class="vitals">');
    vitals.forEach(([labelKey, v]) => {
      h.push('<span><span class="lbl">' + printEsc(t(labelKey)) + ' :</span> <span class="val">'
        + printEsc(v) + '</span></span>');
    });
    h.push('</div>');
  }

  // Each filled specialty sheet, from its fill-time snapshot.
  entries.forEach(entry => {
    h.push('<h2 class="sheet-title">' + printEsc(sheetEntryName(entry)) + '</h2>');
    h.push('<table class="sheet">');
    entry.values.forEach(v => {
      h.push('<tr><td class="lab">' + printEsc(sheetFieldLabel(v)) + '</td>'
        + '<td class="val">' + printEsc(sheetValueDisplay(v)) + '</td></tr>');
    });
    h.push('</table>');
  });

  h.push('<footer>EL GOLEA DEV · ' + printEsc(t('printedAt')) + ' <span class="ltr">'
    + printedAt + '</span></footer>');
  h.push('</body></html>');
  return h.join('\n');
}

async function printConsultation() {
  if (!state.user || state.user.role !== 'DOCTOR') return;
  const err = document.getElementById('consult-error');
  hideError(err);
  // A filled sheet — and the print — hang off a saved consultation row.
  if (!state.consultId && !await ensureConsultation()) {
    showError(err, t('genericError'));
    return;
  }
  const html = await buildConsultationPrintHtml();
  const blob = new Blob([html], { type: 'text/html;charset=UTF-8' });
  const url = URL.createObjectURL(blob);
  window.open(url, '_blank');
  setTimeout(() => URL.revokeObjectURL(url), 60000);
}
document.getElementById('consult-print-btn').addEventListener('click', printConsultation);
