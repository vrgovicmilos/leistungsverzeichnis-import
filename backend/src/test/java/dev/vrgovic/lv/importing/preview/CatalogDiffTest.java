package dev.vrgovic.lv.importing.preview;

import static org.assertj.core.api.Assertions.assertThat;

import dev.vrgovic.lv.catalog.CatalogSnapshot;
import dev.vrgovic.lv.catalog.CatalogSnapshot.AreaTypeView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.CategoryView;
import dev.vrgovic.lv.importing.draft.AreaTypeDraft;
import dev.vrgovic.lv.importing.draft.CategoryDraft;
import dev.vrgovic.lv.importing.draft.ImportDraft;
import dev.vrgovic.lv.importing.preview.ImportPreview.FieldChange;
import dev.vrgovic.lv.importing.preview.ImportPreview.UpdatedRecord;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Verifies {@link CatalogDiff} (spec: import-preview). */
class CatalogDiffTest {

  @Test
  void spellingOnlyChangeIsAnUpdateNotARename() {
    CatalogSnapshot catalog =
        new CatalogSnapshot(
            List.of(new AreaTypeView("Büro")),
            List.of(new CategoryView("Boden", "BODEN", null, "Büro")),
            List.of());
    ImportDraft draft =
        new ImportDraft(
            List.of(new AreaTypeDraft(2, "BÜRO")),
            List.of(new CategoryDraft(2, "boden", "boden", null, "BÜRO")),
            List.of());

    ImportPreview preview = new CatalogDiff().compute(catalog, draft).preview();

    assertThat(preview.areaTypes().updated())
        .containsExactly(
            new UpdatedRecord("BÜRO", List.of(new FieldChange("name", "Büro", "BÜRO"))));
    assertThat(preview.categories().updated())
        .containsExactly(
            new UpdatedRecord(
                "boden",
                List.of(
                    new FieldChange("name", "Boden", "boden"),
                    new FieldChange("code", "BODEN", "boden"))));
    for (ImportPreview.EntityPreview type : List.of(preview.areaTypes(), preview.categories())) {
      assertThat(type.created()).isEmpty();
      assertThat(type.removed()).isEmpty();
    }
    assertThat(preview.hasRemovals()).isFalse();
  }
}
