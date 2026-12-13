package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.ExcelManager
import com.example.util.PdfExporter
import com.example.util.ReportExcelType

private const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
private const val CSV_MIME = "text/csv"

private val REPORT_IMPORT_MIMES = arrayOf(
    XLSX_MIME,
    "application/vnd.ms-excel",
    CSV_MIME,
    "text/comma-separated-values",
    "*/*"
)

@Composable
fun ReportExcelActionBar(
    reportType: ReportExcelType,
    viewModel: KasirViewModel,
    onBuildExportRows: () -> List<List<String>>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coinState by viewModel.coinUiState.collectAsStateWithLifecycle()
    val tagKey = reportType.name.lowercase()
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importReportFromUri(reportType, uri)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val file = ExcelManager.createReportTemplateXlsx(context, reportType)
                    PdfExporter.shareOrOpenFile(
                        context = context,
                        file = file,
                        mimeType = XLSX_MIME,
                        title = "Template ${reportType.title} (.xlsx)"
                    )
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SlateBorder),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("report_template_$tagKey")
            ) {
                Icon(Icons.Default.Download, contentDescription = "Unduh Template", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Template",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = {
                    viewModel.runExportWithCoinCharge(
                        refCode = "XLSX-${reportType.name}-${System.currentTimeMillis()}",
                        exportLabel = "Ekspor XLSX ${reportType.title}"
                    ) {
                        val rows = onBuildExportRows()
                        val file = ExcelManager.exportReportRowsXlsx(context, reportType, rows)
                        PdfExporter.shareOrOpenFile(
                            context = context,
                            file = file,
                            mimeType = XLSX_MIME,
                            title = "Ekspor ${reportType.title} (.xlsx)"
                        )
                    }
                },
                enabled = !coinState.isCoinActionBusy,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = PureWhite),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("report_export_$tagKey")
            ) {
                Icon(Icons.Default.TableView, contentDescription = "Ekspor Excel XLSX", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (coinState.isCoinActionBusy) "Proses..." else "Ekspor XLSX",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    viewModel.runExportWithCoinCharge(
                        refCode = "CSV-${reportType.name}-${System.currentTimeMillis()}",
                        exportLabel = "Ekspor CSV ${reportType.title}"
                    ) {
                        val rows = onBuildExportRows()
                        val file = ExcelManager.exportReportRowsCsv(context, reportType, rows)
                        PdfExporter.shareOrOpenFile(
                            context = context,
                            file = file,
                            mimeType = CSV_MIME,
                            title = "Ekspor ${reportType.title} (.csv)"
                        )
                    }
                },
                enabled = !coinState.isCoinActionBusy,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("report_export_csv_$tagKey")
            ) {
                Icon(Icons.Default.Description, contentDescription = "Ekspor CSV", tint = SuccessGreen, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Ekspor CSV",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SuccessGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = { importLauncher.launch(REPORT_IMPORT_MIMES) },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("report_import_$tagKey")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = "Impor Excel atau CSV", tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Impor File",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Text(
            text = "Standar Ekonom Pro (.xlsx & .csv 10 kolom + KPI + Total) — siap diedit & Impor kembali.",
            style = MaterialTheme.typography.labelSmall,
            color = SlateTextMuted,
            maxLines = 2
        )
    }
}
