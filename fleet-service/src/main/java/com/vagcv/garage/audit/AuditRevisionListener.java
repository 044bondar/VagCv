package com.vagcv.garage.audit;

import org.hibernate.envers.RevisionListener;

/** Записує автора в REVINFO. Той самий {@link CurrentAuditor}, що й для created_by/updated_by. */
public class AuditRevisionListener implements RevisionListener {

    @Override
    public void newRevision(Object revisionEntity) {
        // Envers створює listener сам (не Spring), тому беремо автора статично з SecurityContext.
        ((AuditRevision) revisionEntity).setUsername(new CurrentAuditor().require());
    }
}
