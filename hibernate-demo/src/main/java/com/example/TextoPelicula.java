package com.example;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "film_text")
public class TextoPelicula {

    @Id
    @Column(name = "film_id")
    private Integer id;

    @Column(name = "description")
    private String descripcion;

    @MapsId
    @OneToOne
    @JoinColumn(name = "film_id")
    private Pelicula pelicula;

    protected TextoPelicula() {
    }

    public String getDescripcion() {
        return descripcion;
    }

    public Pelicula getPelicula() {
        return pelicula;
    }
}