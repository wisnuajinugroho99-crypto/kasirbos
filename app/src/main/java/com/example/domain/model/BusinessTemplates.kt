package com.example.domain.model

data class TemplateProductItem(
    val kodeBarcode: String,
    val namaProduk: String,
    val kategori: String,
    val hargaBeli: Long,
    val hargaJual: Long,
    val stok: Int,
    val satuan: String
)

data class BusinessCategoryTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val items: List<TemplateProductItem>
)

object BusinessTemplates {
    val all: List<BusinessCategoryTemplate> = listOf(
        BusinessCategoryTemplate(
            id = "warung",
            title = "Warung",
            subtitle = "Sembako & kebutuhan harian",
            items = listOf(
                TemplateProductItem("WRG001", "Beras Premium 5kg", "Sembako", 64000, 72000, 25, "sak"),
                TemplateProductItem("WRG002", "Minyak Goreng 1L", "Sembako", 15500, 18000, 40, "pcs"),
                TemplateProductItem("WRG003", "Gula Pasir 1kg", "Sembako", 14500, 17500, 35, "kg"),
                TemplateProductItem("WRG004", "Telur Ayam 1kg", "Sembako", 25000, 29000, 30, "kg"),
                TemplateProductItem("WRG005", "Mie Instan Goreng", "Makanan", 2700, 3500, 120, "pcs"),
                TemplateProductItem("WRG006", "Kopi Sachet Kapal Api", "Minuman", 1300, 2000, 100, "pcs"),
                TemplateProductItem("WRG007", "Air Mineral 600ml", "Minuman", 2200, 3500, 72, "btl"),
                TemplateProductItem("WRG008", "Gas LPG 3kg", "Kebutuhan Rumah", 18000, 22000, 15, "tabung")
            )
        ),
        BusinessCategoryTemplate(
            id = "rumah_makan",
            title = "Rumah Makan",
            subtitle = "Menu lauk, nasi & sambal",
            items = listOf(
                TemplateProductItem("RMK001", "Nasi Ayam Bakar", "Paket Nasi", 14000, 22000, 50, "porsi"),
                TemplateProductItem("RMK002", "Nasi Ayam Geprek", "Paket Nasi", 12000, 18000, 50, "porsi"),
                TemplateProductItem("RMK003", "Soto Ayam Lamongan", "Berkuah", 11000, 18000, 40, "porsi"),
                TemplateProductItem("RMK004", "Nasi Goreng Spesial", "Makanan", 12000, 20000, 45, "porsi"),
                TemplateProductItem("RMK005", "Nasi Putih", "Tambahan", 3000, 5000, 100, "porsi"),
                TemplateProductItem("RMK006", "Tempe & Tahu Goreng", "Lauk", 2000, 4000, 80, "pcs"),
                TemplateProductItem("RMK007", "Es Teh Manis", "Minuman", 2000, 5000, 100, "gelas"),
                TemplateProductItem("RMK008", "Es Jeruk Segar", "Minuman", 3500, 7000, 80, "gelas")
            )
        ),
        BusinessCategoryTemplate(
            id = "minuman",
            title = "Minuman",
            subtitle = "Boba, kopi kekinian & teh",
            items = listOf(
                TemplateProductItem("MNM001", "Es Kopi Susu Aren", "Kopi", 8000, 18000, 60, "cup"),
                TemplateProductItem("MNM002", "Americano Iced", "Kopi", 6000, 15000, 50, "cup"),
                TemplateProductItem("MNM003", "Matcha Latte", "Non-Kopi", 9000, 20000, 45, "cup"),
                TemplateProductItem("MNM004", "Brown Sugar Boba Milk", "Boba", 9500, 22000, 50, "cup"),
                TemplateProductItem("MNM005", "Thai Tea Original", "Teh", 5000, 12000, 70, "cup"),
                TemplateProductItem("MNM006", "Lemon Tea Segar", "Teh", 4000, 10000, 70, "cup"),
                TemplateProductItem("MNM007", "Cokelat Klasik Iced", "Non-Kopi", 7000, 16000, 50, "cup"),
                TemplateProductItem("MNM008", "Extra Topping Boba", "Topping", 1500, 4000, 100, "porsi")
            )
        ),
        BusinessCategoryTemplate(
            id = "laundry",
            title = "Laundry",
            subtitle = "Cuci kiloan, setrika & satuan",
            items = listOf(
                TemplateProductItem("LDR001", "Cuci Komplit Reguler (2 Hari)", "Kiloan", 3500, 7000, 999, "kg"),
                TemplateProductItem("LDR002", "Cuci Komplit Express (1 Hari)", "Kiloan", 5500, 12000, 999, "kg"),
                TemplateProductItem("LDR003", "Cuci Kering Lipat", "Kiloan", 2500, 5000, 999, "kg"),
                TemplateProductItem("LDR004", "Setrika Uap Saja", "Kiloan", 2000, 4500, 999, "kg"),
                TemplateProductItem("LDR005", "Cuci Bedcover Besar", "Satuan", 15000, 30000, 999, "pcs"),
                TemplateProductItem("LDR006", "Cuci Boneka / Selimut", "Satuan", 10000, 20000, 999, "pcs"),
                TemplateProductItem("LDR007", "Cuci Sepatu Canvas", "Satuan", 12000, 25000, 999, "psg"),
                TemplateProductItem("LDR008", "Parfum Laundry Ekstra", "Tambahan", 1000, 3000, 999, "order")
            )
        ),
        BusinessCategoryTemplate(
            id = "konter",
            title = "Konter",
            subtitle = "Pulsa, kuota & aksesoris HP",
            items = listOf(
                TemplateProductItem("KNT001", "Voucher Kuota 10GB", "Kuota", 27000, 32000, 40, "pcs"),
                TemplateProductItem("KNT002", "Voucher Kuota 25GB", "Kuota", 48000, 55000, 30, "pcs"),
                TemplateProductItem("KNT003", "Perdana Internet Baru", "Kartu", 18000, 25000, 25, "pcs"),
                TemplateProductItem("KNT004", "Kabel Data Type-C Fast", "Aksesoris", 15000, 35000, 20, "pcs"),
                TemplateProductItem("KNT005", "Adapter Charger 20W", "Aksesoris", 35000, 65000, 15, "pcs"),
                TemplateProductItem("KNT006", "Tempered Glass Full", "Aksesoris", 8000, 25000, 45, "pcs"),
                TemplateProductItem("KNT007", "Softcase Silicone", "Aksesoris", 10000, 25000, 40, "pcs"),
                TemplateProductItem("KNT008", "Earphone Kabel Stereo", "Audio", 18000, 40000, 20, "pcs")
            )
        ),
        BusinessCategoryTemplate(
            id = "apotik",
            title = "Apotik",
            subtitle = "Obat bebas, vitamin & P3K",
            items = listOf(
                TemplateProductItem("APT001", "Paracetamol 500mg Strip", "Obat Demam", 3000, 6000, 60, "strip"),
                TemplateProductItem("APT002", "Vitamin C 500mg Strip", "Vitamin", 8000, 15000, 50, "strip"),
                TemplateProductItem("APT003", "Antasida Obat Maag Strip", "Obat Lambung", 4000, 8000, 45, "strip"),
                TemplateProductItem("APT004", "Obat Batuk Sirup 60ml", "Obat Batuk", 14000, 22000, 30, "btl"),
                TemplateProductItem("APT005", "Minyak Kayu Putih 60ml", "Herbal", 19000, 26000, 35, "btl"),
                TemplateProductItem("APT006", "Plester Luka Box 10s", "P3K", 5000, 10000, 40, "box"),
                TemplateProductItem("APT007", "Alkohol Antiseptik 100ml", "P3K", 7000, 12000, 30, "btl"),
                TemplateProductItem("APT008", "Masker Medis Box 50s", "Alkes", 18000, 30000, 25, "box")
            )
        ),
        BusinessCategoryTemplate(
            id = "fashion",
            title = "Fashion",
            subtitle = "Pakaian, hijab & aksesoris",
            items = listOf(
                TemplateProductItem("FSH001", "Kaos Cotton Combed 30s", "Atasan", 42000, 75000, 35, "pcs"),
                TemplateProductItem("FSH002", "Kemeja Flanel Lengan Panjang", "Atasan", 75000, 135000, 20, "pcs"),
                TemplateProductItem("FSH003", "Celana Chino Panjang", "Bawahan", 85000, 145000, 22, "pcs"),
                TemplateProductItem("FSH004", "Hijab Voal Premium", "Hijab", 22000, 45000, 50, "pcs"),
                TemplateProductItem("FSH005", "Gamis Rayon Motif", "Muslim", 95000, 165000, 18, "pcs"),
                TemplateProductItem("FSH006", "Jaket Hoodie Fleece", "Outerwear", 90000, 160000, 15, "pcs"),
                TemplateProductItem("FSH007", "Kaos Kaki Katun", "Aksesoris", 7000, 15000, 60, "psg"),
                TemplateProductItem("FSH008", "Tas Tote Bag Kanvas", "Tas", 28000, 55000, 25, "pcs")
            )
        ),
        BusinessCategoryTemplate(
            id = "jasa_umum",
            title = "Jasa Umum",
            subtitle = "Fotokopi, servis & layanan",
            items = listOf(
                TemplateProductItem("JSA001", "Print Dokumen Hitam Putih", "Percetakan", 200, 1000, 999, "lbr"),
                TemplateProductItem("JSA002", "Print Dokumen Warna", "Percetakan", 700, 2500, 999, "lbr"),
                TemplateProductItem("JSA003", "Fotokopi A4/F4", "Percetakan", 150, 500, 999, "lbr"),
                TemplateProductItem("JSA004", "Jilid Lakban & Mika", "Percetakan", 2500, 7000, 999, "buku"),
                TemplateProductItem("JSA005", "Laminating A4", "Percetakan", 2000, 5000, 999, "lbr"),
                TemplateProductItem("JSA006", "Jasa Servis Ringan", "Servis", 20000, 50000, 999, "jasa"),
                TemplateProductItem("JSA007", "Potong Rambut Dewasa", "Barbershop", 10000, 30000, 999, "orang"),
                TemplateProductItem("JSA008", "Cuci Motor Bersih", "Otomotif", 5000, 15000, 999, "unit")
            )
        )
    )
}
