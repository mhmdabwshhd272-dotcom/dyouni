package com.smartdebt.manager.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("سياسة الخصوصية") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "سياسة الخصوصية لتطبيق مدير الديون الذكي\n\n" +
                        "1. مقدمة\n" +
                        "نحن نحترم خصوصيتك. تم إعداد هذه السياسة لتوضيح كيفية تعامل التطبيق مع بياناتك.\n\n" +
                        "2. عدم جمع البيانات\n" +
                        "التطبيق لا يطلب إنشاء حساب، ولا تسجيل دخول، ولا يجمع اسمك، ولا بريدك الإلكتروني، ولا رقم هاتفك، ولا موقعك الجغرافي.\n\n" +
                        "3. التخزين المحلي فقط\n" +
                        "جميع البيانات التي تدخلها، مثل أسماء العملاء والديون والمبالغ، يتم حفظها داخل جهازك فقط. لا يتم إرسالها إلى أي خادم، ولا يتم تخزينها على الإنترنت.\n\n" +
                        "4. المشاركة بمبادرة من المستخدم فقط\n" +
                        "التطبيق لا يرسل أي بيانات بشكل تلقائي. عندما تختار مشاركة تقرير، أو إنشاء نسخة احتياطية، فأنت تقوم بذلك بإرادتك.\n\n" +
                        "5. القفل برمز PIN\n" +
                        "عند تفعيل قفل التطبيق، يتم حفظ الرمز داخل جهازك فقط، ولا يتم إرساله إلى أي جهة.\n\n" +
                        "6. عدم وجود إعلانات أو تتبع\n" +
                        "التطبيق لا يعرض أي إعلانات، ولا يستخدم أدوات تحليلات، ولا أدوات تتبع، ولا يشارك بياناتك مع أي طرف ثالث.\n\n" +
                        "7. تحكم المستخدم الكامل\n" +
                        "يمكنك في أي وقت تعديل بياناتك أو حذفها. عند حذف التطبيق من جهازك، يتم حذف جميع البيانات نهائيا.\n\n" +
                        "8. خصوصية الأطفال\n" +
                        "التطبيق غير مخصص للأطفال دون سن 13 عاما، ولا يجمع أي بيانات منهم.\n\n" +
                        "آخر تحديث: 21 ديسمبر 2026",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}
