package nl.vdzon.hkh.zoekproeftuin.source.internal.database

import nl.vdzon.hkh.zoekproeftuin.inspection.TableOwner

/** Alleen-lezen toegang tot de tabellen van deze module in de lokale proef. */
internal interface SourceTablesRepository : TableOwner
