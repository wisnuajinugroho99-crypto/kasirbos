/**
 * Google Apps Script (Code.gs) untuk Kasir KU
 * Pemilik / Admin Project: wisnuajinugroho999@gmail.com
 *
 * Cara Deploy:
 * 1. Buka Google Spreadsheet Database_Kasir_KU -> Extensions -> Apps Script
 * 2. Tempel seluruh kode ini ke Code.gs dan simpan
 * 3. Deploy -> New deployment -> Web app
 * 4. Execute as: Me (wisnuajinugroho999@gmail.com)
 * 5. Who has access: Anyone
 * 6. Salin URL Web App (/exec) lalu tempel di Pengaturan -> Integrasi Google Apps Script pada aplikasi Kasir KU.
 */

const ALLOWED_OWNER_EMAIL = "wisnuajinugroho999@gmail.com";

const SHEET_HEADERS = {
  Users: ["id", "nama", "username", "password", "role", "email", "foto_url"],
  Produk: ["id", "kode_barcode", "nama_produk", "kategori", "harga_beli", "harga_jual", "stok", "satuan", "foto_url"],
  Transaksi: ["id_transaksi", "tanggal", "waktu", "kasir", "metode_pesanan", "metode_bayar", "total_harga", "bayar", "kembalian", "status", "detail_item_json"],
  Arus_Kas: ["id_kas", "tanggal", "waktu", "jenis_transaksi", "metode", "nominal", "keterangan", "input_oleh"],
  Pelanggan: ["id", "nama", "no_telepon", "alamat", "catatan", "total_transaksi", "total_belanja", "total_hutang", "updated_at_ms"],
  Pengaturan_Toko: ["nama_warung", "alamat", "no_telepon", "catatan_struk", "logo_url", "printer_modul", "printer_tipe", "kertas_ukuran", "tampil_alamat", "tampil_telp"]
};

function doGet(e) {
  return jsonOutput({
    status: "ok",
    service: "Kasir KU Apps Script Bridge",
    ownerEmail: ALLOWED_OWNER_EMAIL,
    timestamp: new Date().toISOString()
  });
}

function doPost(e) {
  const lock = LockService.getScriptLock();
  lock.waitLock(15000);
  try {
    const raw = (e && e.postData && e.postData.contents) ? e.postData.contents : "{}";
    const body = JSON.parse(raw);
    const action = String(body.action || "ping");
    const ss = body.spreadsheetId
      ? SpreadsheetApp.openById(String(body.spreadsheetId))
      : SpreadsheetApp.getActiveSpreadsheet();

    if (!ss) {
      return jsonOutput({ status: "error", message: "Spreadsheet tidak ditemukan." });
    }

    if (action === "ping") {
      return jsonOutput({
        status: "ok",
        message: "Koneksi Google Apps Script berhasil!",
        spreadsheetName: ss.getName(),
        ownerEmail: ALLOWED_OWNER_EMAIL
      });
    }

    const data = body.data || {};
    if (action === "replace_sheet" && data.sheet && Array.isArray(data.rows)) {
      const sheet = ensureSheet(ss, String(data.sheet));
      const headers = SHEET_HEADERS[data.sheet] || [];
      const rows = data.rows;
      sheet.clearContents();
      const allRows = headers.length > 0 ? [headers].concat(rows) : rows;
      if (allRows.length > 0) {
        sheet.getRange(1, 1, allRows.length, allRows[0].length).setValues(allRows);
      }
      return jsonOutput({ status: "ok", sheet: data.sheet, writtenRows: rows.length });
    }

    if (action === "append_row" && data.sheet && Array.isArray(data.row)) {
      const sheet = ensureSheet(ss, String(data.sheet));
      sheet.appendRow(data.row);
      return jsonOutput({ status: "ok", sheet: data.sheet });
    }

    return jsonOutput({ status: "ok", action: action });
  } catch (err) {
    return jsonOutput({
      status: "error",
      message: err && err.message ? err.message : String(err)
    });
  } finally {
    lock.releaseLock();
  }
}

function ensureSheet(ss, sheetName) {
  let sheet = ss.getSheetByName(sheetName);
  if (!sheet) {
    sheet = ss.insertSheet(sheetName);
  }
  const headers = SHEET_HEADERS[sheetName];
  if (headers && sheet.getLastRow() === 0) {
    sheet.getRange(1, 1, 1, headers.length).setValues([headers]);
  }
  return sheet;
}

function jsonOutput(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
