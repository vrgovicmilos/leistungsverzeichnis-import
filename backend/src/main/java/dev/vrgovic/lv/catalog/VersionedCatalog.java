package dev.vrgovic.lv.catalog;

/** A tenant's catalog together with the version it was read at (0 before the first commit). */
public record VersionedCatalog(long version, CatalogSnapshot catalog) {}
