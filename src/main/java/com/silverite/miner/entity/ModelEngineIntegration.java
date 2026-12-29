package com.silverite.miner.entity;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import org.bukkit.entity.Entity;

import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Satu-satunya tempat yang menyentuh API ModelEngine. */
public final class ModelEngineIntegration {
    private final Logger log;
    private boolean scaleWarned;

    public ModelEngineIntegration(Logger log) {
        this.log = log;
    }

    public boolean exists(String modelId) {
        try {
            return ModelEngineAPI.createActiveModel(modelId) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Aman dipanggil berulang: model hanya ditambahkan jika belum terpasang. */
    public boolean attach(Entity entity, String modelId, double scale) {
        try {
            ModeledEntity modeled = ModelEngineAPI.getModeledEntity(entity);
            if (modeled == null) modeled = ModelEngineAPI.createModeledEntity(entity);
            if (modeled == null) return false;
            if (!modeled.getModels().containsKey(modelId)) {
                for (String old : new ArrayList<>(modeled.getModels().keySet())) modeled.removeModel(old);
                ActiveModel model = ModelEngineAPI.createActiveModel(modelId);
                if (model == null) return false;
                if (scale > 0 && scale != 1.0) applyScale(model, scale);
                modeled.addModel(model, false);
            }
            modeled.setBaseEntityVisible(false);
            return true;
        } catch (RuntimeException e) {
            log.log(Level.WARNING, "ModelEngine gagal memasang model " + modelId, e);
            return false;
        }
    }

    public void removeModels(Entity entity) {
        ModeledEntity modeled = ModelEngineAPI.getModeledEntity(entity);
        if (modeled == null) return;
        for (String id : new ArrayList<>(modeled.getModels().keySet())) modeled.removeModel(id);
    }

    public void destroy(Entity entity) {
        ModeledEntity modeled = ModelEngineAPI.getModeledEntity(entity);
        if (modeled == null) return;
        removeModels(entity);
        modeled.destroy();
    }

    // setScale tidak ada di semua build R4, jadi dipanggil lewat interface publiknya secara aman.
    private void applyScale(ActiveModel model, double scale) {
        try {
            ActiveModel.class.getMethod("setScale", double.class).invoke(model, scale);
        } catch (ReflectiveOperationException e) {
            if (!scaleWarned) {
                log.warning("Versi ModelEngine ini tidak mendukung scale; perbesar model di Blockbench.");
                scaleWarned = true;
            }
        }
    }
}
