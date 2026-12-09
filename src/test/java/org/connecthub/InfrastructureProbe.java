package org.connecthub;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Maps the existing test-only Flyway table; never included in the normal application. */
@Entity
@Table(name = "connecthub_test_migration_probe")
public class InfrastructureProbe {
    @Id
    private Integer id;

    @Column(name = "value", nullable = false, length = 16)
    private String value;

    protected InfrastructureProbe() { }

    public InfrastructureProbe(int id, String value) {
        this.id = id;
        this.value = value;
    }

    public Integer getId() { return id; }
    public String getValue() { return value; }
}
