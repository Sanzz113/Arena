package com.arenahub.dao;

import com.arenahub.exception.ConflictException;
import com.arenahub.model.Jugador;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransactionManagerTest extends AbstractDaoTest {

    @Test
    void confirmaLosCambiosSiTodoVaBien() {
        tx.transactional(() -> {
            jugadorDao.insert(new Jugador(null, "uno", "uno@mail.com"));
            jugadorDao.insert(new Jugador(null, "dos", "dos@mail.com"));
            return null;
        });

        assertEquals(2, jugadorDao.findAll().size());
    }

    @Test
    void haceRollbackDeTodoSiAlgunPasoFalla() {
        assertThrows(ConflictException.class, () -> tx.transactional(() -> {
            jugadorDao.insert(new Jugador(null, "uno", "uno@mail.com"));
            jugadorDao.insert(new Jugador(null, "dos", "dos@mail.com"));
            throw new ConflictException("fallo simulado a mitad de la operación");
        }));

        assertEquals(0, jugadorDao.findAll().size(), "No debe quedar ninguna fila: rollback completo");
    }

    @Test
    void unaViolacionDeRestriccionDentroDeLaTransaccionDeshaceLosPasosPrevios() {
        jugadorDao.insert(new Jugador(null, "existente", "existente@mail.com"));

        assertThrows(RuntimeException.class, () -> tx.transactional(() -> {
            jugadorDao.insert(new Jugador(null, "nuevo", "nuevo@mail.com"));
            return jugadorDao.insert(new Jugador(null, "otro", "existente@mail.com")); // email duplicado
        }));

        assertEquals(1, jugadorDao.findAll().size());
    }

    @Test
    void lasTransaccionesAnidadasSeUnenALaExterior() {
        assertThrows(IllegalStateException.class, () -> tx.transactional(() -> {
            tx.transactional(() -> jugadorDao.insert(new Jugador(null, "interno", "int@mail.com")));
            throw new IllegalStateException("fallo en la exterior");
        }));

        assertEquals(0, jugadorDao.findAll().size());
    }
}
