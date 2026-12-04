package com.example;

import java.math.BigDecimal;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;

public class EjercicioTransacciones {

    public static void main(String[] args) {
        try (EntityManagerFactory emf = Persistence.createEntityManagerFactory("aulaPU")) {

            // LEER LA TARIFA CON EM Y GUARDAR LA TARIFA CON EM Y TX
            System.out.println("CONSULTA SIN TX VS ESCRITURA CON TX ");

            // Leer la tarifa con em
            try (EntityManager em = emf.createEntityManager()) {
                Pelicula p = em.find(Pelicula.class, 1);
                if (p != null) {
                    System.out.println("Tarifa inicial (solo lectura): " + p.getTarifa());
                }
            }

            // Guardar la tarifa con em y tx
            try (EntityManager em = emf.createEntityManager()) {
                EntityTransaction tx = em.getTransaction();
                tx.begin();
                try {
                    Pelicula p = em.find(Pelicula.class, 1);
                    if (p == null) {
                        throw new IllegalArgumentException("La película no existe");
                    }
                    p.setTarifa(new BigDecimal("3.99"));
                    tx.commit();
                    System.out.println("Tarifa actualizada a 3.99 con commit.");
                } catch (RuntimeException e) {
                    if (tx.isActive()) {
                        tx.rollback();
                    }
                    throw e;
                }
            }

            // PÁGINA 11: DOS CAMBIOS, UNA TRANSACCIÓN (actualizarCatalogo)

            System.out.println("ATOMICIDAD CON ROLLBACK Y COMMIT");
            int filmId = 1;
            int categoriaId = 2;
            BigDecimal nuevaTarifa = new BigDecimal("4.99");

            comprobarEstado(emf, filmId, categoriaId, "1. Estado inicial antes de probar");

            // Prueba 1: Ejecutar con rollback() (los dos cambios se deshacen juntos)
            actualizarCatalogo(emf, filmId, categoriaId, nuevaTarifa, false);
            comprobarEstado(emf, filmId, categoriaId, "2. Después de ROLLBACK (conserva tarifa y sin categoría 2)");

            // Prueba 2: Ejecutar con commit() (los dos cambios se guardan juntos)
            actualizarCatalogo(emf, filmId, categoriaId, nuevaTarifa, true);
            comprobarEstado(emf, filmId, categoriaId, "3. Después de COMMIT (tarifa 4.99 y categoría 2 vinculada)");
        }
    }

    // Método de la página 11 adaptado para probar tanto rollback como commit
    static void actualizarCatalogo(EntityManagerFactory emf,
            int filmId, int categoriaId, BigDecimal nuevaTarifa, boolean confirmar) {
        try (EntityManager em = emf.createEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            tx.begin();
            try {
                Pelicula pelicula = em.find(Pelicula.class, filmId);
                if (pelicula == null) {
                    throw new IllegalArgumentException("La película no existe");
                }
                Categoria categoria = em.find(Categoria.class, categoriaId);
                if (categoria == null) {
                    throw new IllegalArgumentException("La categoría no existe");
                }
                boolean yaVinculada = pelicula.getCategorias().stream()
                        .anyMatch(c -> c.getId().equals(categoria.getId()));
                if (yaVinculada) {
                    throw new IllegalArgumentException("Categoría ya vinculada");
                }
                pelicula.setTarifa(nuevaTarifa);
                pelicula.getCategorias().add(categoria);
                em.flush();

                if (confirmar) {
                    tx.commit();
                } else {
                    tx.rollback();
                }
            } catch (RuntimeException e) {
                if (tx.isActive()) {
                    tx.rollback();
                }
                throw e;
            }
        }
    }

    // Comprobación desde un gestor nuevo
    private static void comprobarEstado(EntityManagerFactory emf, int filmId, int categoriaId, String etiqueta) {
        try (EntityManager em = emf.createEntityManager()) {
            Pelicula p = em.find(Pelicula.class, filmId);
            boolean tieneCategoria = p.getCategorias().stream()
                    .anyMatch(c -> c.getId().equals(categoriaId));
            System.out.println(etiqueta + " -> Tarifa: " + p.getTarifa() + " | Categoría " + categoriaId
                    + " vinculada: " + tieneCategoria);
        }
    }
}