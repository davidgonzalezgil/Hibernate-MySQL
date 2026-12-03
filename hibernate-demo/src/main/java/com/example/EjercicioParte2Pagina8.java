package com.example;

import java.math.BigDecimal;
import java.util.List;

import org.hibernate.Session;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;

public class EjercicioParte2Pagina8 {

    public static void main(String[] args) {
        try (EntityManagerFactory emf = Persistence.createEntityManagerFactory("aulaPU")) {

            // PRUEBA LOS CUATRO ESTADOS CON contains()

            System.out.println("CUATRO ESTADOS DE UNA ENTIDAD");
            try (EntityManager em = emf.createEntityManager()) {
                Pelicula nueva = new Pelicula(); // Nueva
                System.out.println("Nueva: " + em.contains(nueva)); // false

                Pelicula p = em.find(Pelicula.class, 1); // Gestionada
                System.out.println("Gestionada: " + em.contains(p)); // true

                em.detach(p); // Separada
                System.out.println("Separada: " + em.contains(p)); // false

                EntityTransaction tx = em.getTransaction();
                tx.begin();
                try {
                    Pelicula otra = em.find(Pelicula.class, 1);
                    em.remove(otra); // Marcada para borrar
                    System.out.println("Eliminada: " + em.contains(otra)); // false
                } finally {
                    tx.rollback(); // La fila se conserva
                }
            }

            // PRUEBA GUIADA - CAMBIO GESTIONADO Y CAMBIO EN MEMORIA

            System.out.println(" CAMBIO GESTIONADO VS SEPARADO ");
            int id = 1;
            Pelicula separada;
            BigDecimal tarifaConfirmada;

            try (EntityManager em = emf.createEntityManager()) {
                EntityTransaction tx = em.getTransaction();
                tx.begin();
                try {
                    separada = em.find(Pelicula.class, id);
                    if (separada == null) {
                        throw new IllegalArgumentException("La película no existe");
                    }
                    BigDecimal anterior = separada.getTarifa();
                    tarifaConfirmada = anterior.add(new BigDecimal("0.10"));
                    separada.setTarifa(tarifaConfirmada);
                    System.out.println("Gestionada: " + em.contains(separada));
                    tx.commit();
                } catch (RuntimeException e) {
                    if (tx.isActive()) {
                        tx.rollback();
                    }
                    throw e;
                }
            }

            // Modificación fuera del gestor
            separada.setTarifa(tarifaConfirmada.add(new BigDecimal("0.10")));
            try (EntityManager em = emf.createEntityManager()) {
                System.out.println("En memoria: " + separada.getTarifa());
                System.out.println("En MySQL: " + em.find(Pelicula.class, id).getTarifa());
            }

            // DE detach() A merge() (EjemploDetachMerge)

            System.out.println("PRUEBA detach() Y merge()");
            Pelicula separadaMerge;
            try (EntityManager em = emf.createEntityManager()) {
                separadaMerge = em.find(Pelicula.class, id);
                if (separadaMerge == null) {
                    throw new IllegalArgumentException("La película no existe");
                }
                em.detach(separadaMerge);
            }

            BigDecimal nuevaTarifa = separadaMerge.getTarifa().add(new BigDecimal("0.10"));
            separadaMerge.setTarifa(nuevaTarifa);
            System.out.println("En memoria: " + nuevaTarifa);
            System.out.println("Antes de merge: " + leerTarifa(emf, id));

            try (EntityManager em = emf.createEntityManager()) {
                EntityTransaction tx = em.getTransaction();
                tx.begin();
                try {
                    Pelicula gestionada = em.merge(separadaMerge);
                    System.out.println("Original: " + em.contains(separadaMerge));
                    System.out.println("Devuelta: " + em.contains(gestionada));
                    tx.commit();
                } catch (RuntimeException error) {
                    if (tx.isActive()) {
                        tx.rollback();
                    }
                    throw error;
                }
            }
            System.out.println("Tras commit: " + leerTarifa(emf, id));

            // RELACIONES
            System.out.println("RELACIONES CATEGORÍA Y FICHA (film_text)");
            try (EntityManager em = emf.createEntityManager()) {
                Pelicula peliConCategorias = em.find(Pelicula.class, id);
                if (peliConCategorias != null) {
                    System.out.println("Categorías de '" + peliConCategorias.getTitulo() + "':");
                    peliConCategorias.getCategorias()
                            .forEach(c -> System.out.println("- " + c.getId() + ": " + c.getNombre()));
                }

                TextoPelicula texto = em.find(TextoPelicula.class, id);
                if (texto != null) {
                    System.out.println("Ficha OneToOne -> " + texto.getPelicula().getTitulo());
                    System.out.println("Sinopsis: " + texto.getDescripcion());
                }
            }

            // PÁGINA 8: LA MISMA CONSULTA EN HQL TIPADO Y SQL NATIVO

            System.out.println("HQL VS SQL NATIVO (CATEGORÍA 2) ");
            try (EntityManager em = emf.createEntityManager()) {
                int categoriaId = 2;

                List<Pelicula> hql = em.createQuery("""
                        select p
                        from Pelicula p join p.categorias c
                        where c.id = :categoria
                        order by p.id
                        """, Pelicula.class)
                        .setParameter("categoria", categoriaId)
                        .getResultList();

                Session session = em.unwrap(Session.class);
                List<Pelicula> sql = session.createNativeQuery("""
                        select f.*
                        from film f join film_category fc on fc.film_id = f.film_id
                        where fc.category_id = :categoria
                        order by f.film_id
                        """, Pelicula.class)
                        .setParameter("categoria", categoriaId)
                        .getResultList();

                List<Integer> idsHql = hql.stream().map(Pelicula::getId).toList();
                List<Integer> idsSql = sql.stream().map(Pelicula::getId).toList();

                System.out.println("Total HQL: " + idsHql.size() + " | Total SQL: " + idsSql.size());
                System.out.println("Coinciden: " + idsHql.equals(idsSql));
            }
        }
    }

    private static BigDecimal leerTarifa(EntityManagerFactory emf, int id) {
        try (EntityManager em = emf.createEntityManager()) {
            return em.find(Pelicula.class, id).getTarifa();
        }
    }

}