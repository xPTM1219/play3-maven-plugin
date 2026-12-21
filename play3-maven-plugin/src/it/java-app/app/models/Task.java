package models;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import io.ebean.Model;

@Entity
public class Task extends Model {

    @Id
    public Long id;

    public String name;

}
