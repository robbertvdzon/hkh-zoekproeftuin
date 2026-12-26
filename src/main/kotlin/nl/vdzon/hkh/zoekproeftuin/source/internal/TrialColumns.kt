package nl.vdzon.hkh.zoekproeftuin.source.internal

/** Kolommen zijn nulgebaseerd. Onbekende en lege rubrieken blijven integraal in raw_line. */
internal object TrialColumns {
    private val shared = mapOf(
        0 to "zcbs_id1", 1 to "zcbs_id2", 19 to "internal_notes", 21 to "internet_publication",
        32 to "new_date", 33 to "desc_date", 34 to "modified"
    )

    /** Expliciete vrijgave voor zoeken en modelinvoer. Overige waarden blijven alleen lokaal. */
    val publicNames = listOf(
        "title", "description", "author", "publication_year", "photographer", "photo_date",
        "surname", "first_names", "birth_date", "death_date", "age", "album", "album_number",
        "birth_place", "buyers_or_borrowers", "cadastre_reference", "category", "dating",
        "death_place", "dimensions", "district", "document_date", "edition", "gender", "genre",
        "groenlandt_reference", "isbn_issn", "issue", "keyword", "language", "maker", "material",
        "medium", "meeuwis_reference", "notes", "page_count", "page_number", "parcel_size",
        "place", "price_or_loan", "property_or_loan", "publication_type", "publisher", "religion",
        "resting_place", "sellers_or_lenders", "spouse_first_names", "spouse_surname", "street",
        "subcategory", "theme", "transaction_date", "transaction_kind", "volume_count", "ocr"
    )

    fun mapping(layout: ExportLayout): Map<Int, String> = shared + when (layout) {
        ExportLayout.ARCHIEF -> mapOf(
            3 to "publication_type", 4 to "keyword", 5 to "title",
            6 to "description", 7 to "author", 8 to "document_date",
            9 to "publisher", 10 to "condition_text", 11 to "page_count",
            12 to "acquisition", 13 to "owner", 14 to "inventory_number",
            15 to "folder_number", 16 to "box_number", 18 to "additional_material",
            22 to "original_archive", 24 to "theme", 25 to "place",
            26 to "street", 27 to "local_path"
        )
        ExportLayout.ARTIKELEN -> mapOf(
            3 to "category", 4 to "subcategory", 5 to "title",
            6 to "description", 7 to "author", 8 to "publication_year",
            15 to "shelf_location", 17 to "notes", 22 to "medium",
            23 to "issue", 24 to "publisher", 25 to "page_number",
            26 to "page_count"
        )
        ExportLayout.BEELDBANK -> mapOf(
            5 to "title", 6 to "description", 7 to "photographer",
            8 to "photo_date", 9 to "technical_notes", 12 to "place",
            13 to "district", 14 to "street", 15 to "photo_number",
            18 to "shelf_location", 22 to "album", 23 to "album_number",
            24 to "theme", 29 to "acquisition", 30 to "acquired_from",
            31 to "extra_images"
        )
        ExportLayout.BIDPRENT -> mapOf(
            3 to "resting_place", 4 to "gender", 5 to "surname",
            6 to "birth_place", 7 to "first_names", 8 to "birth_date",
            9 to "age", 11 to "spouse_first_names", 12 to "donor",
            13 to "waiver_date", 15 to "storage_location", 22 to "death_date",
            23 to "death_place", 24 to "religion", 25 to "original_present",
            26 to "notes", 28 to "spouse_surname", 31 to "extra_images"
        )
        ExportLayout.LIBRARY -> mapOf(
            3 to "genre", 4 to "book_code", 5 to "title",
            6 to "description", 7 to "author", 8 to "publication_year",
            9 to "publisher", 11 to "dimensions", 12 to "acquisition",
            13 to "owner", 15 to "shelf_number", 16 to "cabinet_number",
            22 to "medium", 23 to "volume_count", 24 to "language",
            25 to "edition", 26 to "isbn_issn", 28 to "page_count"
        )
        ExportLayout.OBJECTEN -> mapOf(
            3 to "theme", 5 to "title", 6 to "description",
            7 to "maker", 8 to "dating", 9 to "material",
            10 to "photo_references", 11 to "dimensions", 12 to "acquisition",
            13 to "acquired_from", 14 to "object_date", 15 to "old_location",
            16 to "depot", 18 to "exhibition_use", 27 to "permanent_location",
            29 to "object_number", 30 to "shelf_number", 31 to "box_number"
        )
        ExportLayout.TRANSCRIPTIES -> mapOf(
            3 to "transaction_kind", 4 to "transaction_date", 5 to "title",
            6 to "property_or_loan", 7 to "buyers_or_borrowers", 8 to "sellers_or_lenders",
            17 to "parcel_size", 18 to "cadastre_reference", 25 to "meeuwis_reference",
            26 to "groenlandt_reference", 28 to "sort_year", 31 to "price_or_loan"
        )
    }
}
