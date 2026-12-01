package com.example;

import java.math.BigDecimal;
import java.util.List;

import org.hibernate.Session;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;
import jakarta.persistence.Tuple;

public class Main {
    public static void main(String[] args) {

        // EJERCICIO APUNTES HIBERNATE
        try (EntityManagerFactory emfAula = Persistence.createEntityManagerFactory("aulaPU")) {

            // VERIFICAR EL PUNTO DE PARTIDA
            try (EntityManager emAula = emfAula.createEntityManager()) {
                System.out.println("verifica el punto de partida");
                Object esquema = emAula.createNativeQuery("SELECT DATABASE()").getSingleResult();
                System.out.println("Base de datos conectada: " + esquema);

                Pelicula existente = emAula.find(Pelicula.class, 1);
                System.out.println("Búsqueda ID 1: "
                        + (existente != null
                                ? existente.getId() + " | " + existente.getTitulo() + " | " + existente.getTarifa()
                                : "null"));

                Pelicula inexistente = emAula.find(Pelicula.class, 99999);
                System.out.println("Búsqueda ID 99999: "
                        + (inexistente != null ? inexistente.getTitulo() : "null"));

                Session sesion = emAula.unwrap(Session.class);

                // COMBINA FILTROS Y PARAMETROS
                System.out.println("combina filtros y parametros");
                String patron = "B%";
                BigDecimal tarifaMin = new BigDecimal("0.99");
                BigDecimal tarifaMax = new BigDecimal("2.99");
                List<Integer> idiomas = List.of(1, 2);

                List<Pelicula> filtradas = sesion.createSelectionQuery("""
                        from Pelicula p
                        where p.titulo ilike :patron
                          and p.tarifa between :minima and :maxima
                          and p.idiomaId in (:idiomas)
                        order by p.titulo asc, p.id asc
                        """, Pelicula.class)
                        .setParameter("patron", patron)
                        .setParameter("minima", tarifaMin)
                        .setParameter("maxima", tarifaMax)
                        .setParameterList("idiomas", idiomas)
                        .getResultList();

                System.out.println("Total películas filtradas: " + filtradas.size());
                filtradas.forEach(p -> System.out.println(
                        p.getId() + " | " + p.getTitulo() + " | Tarifa: " + p.getTarifa()));

                // COMPARA DOS PAGINAS
                System.out.println("compara dos paginas");
                int tamanoPagina = 5;
                for (int numPagina = 1; numPagina <= 2; numPagina++) {
                    int offset = (numPagina - 1) * tamanoPagina;
                    List<Pelicula> pagina = sesion.createSelectionQuery("""
                            from Pelicula p
                            where p.titulo ilike :patron
                              and p.tarifa between :minima and :maxima
                              and p.idiomaId in (:idiomas)
                            order by p.titulo asc, p.id asc
                            """, Pelicula.class)
                            .setParameter("patron", patron)
                            .setParameter("minima", tarifaMin)
                            .setParameter("maxima", tarifaMax)
                            .setParameterList("idiomas", idiomas)
                            .setFirstResult(offset)
                            .setMaxResults(tamanoPagina)
                            .getResultList();

                    System.out.println("-- Página " + numPagina + " (offset = " + offset + ") --");
                    if (pagina.isEmpty()) {
                        System.out.println("(Página vacía)");
                    } else {
                        pagina.forEach(p -> System.out.println(
                                p.getId() + " | " + p.getTitulo() + " | Tarifa: " + p.getTarifa()));
                    }
                }

                // AGRUPA Y PROYECTA
                System.out.println("agrupa y proyecta");
                List<Tuple> resumenIdiomas = sesion.createSelectionQuery("""
                        select i.nombre as idioma, count(p) as total, max(p.tarifa) as maxima
                        from Pelicula p
                        join p.idioma i
                        group by i.id, i.nombre
                        having count(p) >= :minimo
                        order by count(p) desc, i.id asc
                        """, Tuple.class)
                        .setParameter("minimo", 2L)
                        .getResultList();

                for (Tuple fila : resumenIdiomas) {
                    System.out.println(fila.get("idioma", String.class)
                            + " | Total películas: " + fila.get("total", Long.class)
                            + " | Tarifa máx: " + fila.get("maxima", BigDecimal.class));
                }
            }

            // COMPRUEBA ESCRITURA Y LECTURA
            System.out.println("comprueba escritura y lectura");
            int idGenerado;

            // Alta con persist() y commit()
            try (EntityManager emAlta = emfAula.createEntityManager()) {
                EntityTransaction tx = emAlta.getTransaction();
                tx.begin();
                if (emAlta.find(Idioma.class, 1) == null) {
                    throw new IllegalStateException("El idioma 1 debe existir");
                }
                Pelicula nueva = new Pelicula("practica", 1, new BigDecimal("2.99"));
                emAlta.persist(nueva);
                emAlta.flush();
                idGenerado = nueva.getId();
                tx.commit();
            }
            System.out.println("ID generado en el alta: " + idGenerado);
            try (EntityManager emVerif = emfAula.createEntityManager()) {
                Pelicula p = emVerif.find(Pelicula.class, idGenerado);
                System.out.println("5.1 Tras ALTA -> "
                        + (p == null ? "Sin fila" : p.getId() + " | " + p.getTitulo() + " | " + p.getTarifa()));
            }

            // Modificacion con setter y commit()
            try (EntityManager emMod = emfAula.createEntityManager()) {
                EntityTransaction tx = emMod.getTransaction();
                tx.begin();
                Pelicula p = emMod.find(Pelicula.class, idGenerado);
                p.setTarifa(new BigDecimal("3.49"));
                tx.commit();
            }
            try (EntityManager emVerif = emfAula.createEntityManager()) {
                Pelicula p = emVerif.find(Pelicula.class, idGenerado);
                System.out.println("5.2 Tras SETTER a 3.49 -> "
                        + (p == null ? "Sin fila" : p.getId() + " | " + p.getTitulo() + " | " + p.getTarifa()));
            }

            // Prueba con setter + flush() y rollback()
            try (EntityManager emRb = emfAula.createEntityManager()) {
                EntityTransaction tx = emRb.getTransaction();
                tx.begin();
                Pelicula p = emRb.find(Pelicula.class, idGenerado);
                p.setTarifa(new BigDecimal("4.49"));
                emRb.flush();
                tx.rollback();
            }
            try (EntityManager emVerif = emfAula.createEntityManager()) {
                Pelicula p = emVerif.find(Pelicula.class, idGenerado);
                System.out.println("5.3 Tras SETTER a 4.49 + flush (rollback -> conserva 3.49) -> "
                        + (p == null ? "Sin fila" : p.getId() + " | " + p.getTitulo() + " | " + p.getTarifa()));
            }

            // Update HQL con executeUpdate() y commit()
            try (EntityManager emHql = emfAula.createEntityManager()) {
                EntityTransaction tx = emHql.getTransaction();
                tx.begin();
                Session sesion = emHql.unwrap(Session.class);
                int afectadas = sesion.createMutationQuery("""
                        update Pelicula p
                        set p.tarifa = :tarifa
                        where p.id = :id and p.titulo = :titulo
                        """)
                        .setParameter("tarifa", new BigDecimal("3.99"))
                        .setParameter("id", idGenerado)
                        .setParameter("titulo", "practica")
                        .executeUpdate();
                System.out.println("Filas afectadas por UPDATE HQL: " + afectadas);
                tx.commit();
            }
            try (EntityManager emVerif = emfAula.createEntityManager()) {
                Pelicula p = emVerif.find(Pelicula.class, idGenerado);
                System.out.println("5.4 Tras UPDATE HQL a 3.99 (commit) -> "
                        + (p == null ? "Sin fila" : p.getId() + " | " + p.getTitulo() + " | " + p.getTarifa()));
            }
        }

        EntityManagerFactory emf = Persistence.createEntityManagerFactory("default");
        EntityManager em = emf.createEntityManager();

        try {
            // lecturas
            System.out.println("Actores");
            List<Actor> actores = em.createQuery("SELECT a FROM Actor a", Actor.class)
                    .setMaxResults(10)
                    .getResultList();

            for (Actor actor : actores) {
                System.out.println(actor);
            }

            System.out.println("Peliculas");
            List<Pelicula> peliculas = em.createQuery("SELECT p FROM Pelicula p", Pelicula.class)
                    .setMaxResults(10)
                    .getResultList();

            for (Pelicula p : peliculas) {
                System.out.println(p);
            }

            // modificar y deshacer
            System.out.println("prueba de update y rollback");
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Pelicula pelicula = em.find(Pelicula.class, (short) 1);
                if (pelicula != null) {
                    BigDecimal anterior = pelicula.getTarifa();
                    pelicula.setTarifa(anterior.add(new BigDecimal("0.10")));
                    em.flush();
                    System.out.println("Antes: " + anterior);
                    System.out.println("En la transaccion: " + pelicula.getTarifa());
                }
                tx.rollback();
            } catch (RuntimeException e) {
                if (tx.isActive()) {
                    tx.rollback();
                }
                throw e;
            }

            try (EntityManager verificacion = emf.createEntityManager()) {
                Pelicula pelicula = verificacion.find(Pelicula.class, (short) 1);
                if (pelicula != null) {
                    System.out.println("Tras rollback: " + pelicula.getTarifa());
                }
            }

            // actividad SAKILA
            System.out.println("\n--- LISTADO COMPLETO DE ACTORES (ORDENADOS POR ID) ---");
            List<Actor> todosActores = em.createQuery("from Actor a order by a.actorId", Actor.class)
                    .getResultList();

            for (Actor a : todosActores) {
                System.out.println(a.getActorId() + " | " + a.getFirstName() + " | " + a.getLastName());
            }
            System.out.println("Total de actores: " + todosActores.size());

            System.out.println("\n--- PELÍCULAS DEL ACTOR CON ID 1 ---");
            Actor actor1 = em.find(Actor.class, (short) 1);
            if (actor1 != null) {
                System.out.println("Actor: " + actor1.getFirstName() + " " + actor1.getLastName());

                List<Film> peliculasActor1 = actor1.getFilms();
                peliculasActor1.sort((f1, f2) -> f1.getTitle().compareToIgnoreCase(f2.getTitle()));

                for (Film f : peliculasActor1) {
                    System.out.println("- " + f.getTitle());
                }
                System.out.println("Total de películas del actor 1: " + peliculasActor1.size());
            }

        } finally {
            em.close();
            emf.close();
        }
    }
}