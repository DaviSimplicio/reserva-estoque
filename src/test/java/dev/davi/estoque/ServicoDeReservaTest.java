package dev.davi.estoque;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServicoDeReservaTest {

    private ServicoDeReserva servico;

    @BeforeEach
    void preparar() {
        servico = new ServicoDeReserva(new BancoDeDados("teste" + UUID.randomUUID().toString().replace("-", "")));
    }

    @Test
    void reservaDebitaOEstoque() {
        servico.cadastrarProduto("A", 10);

        Reserva reserva = servico.reservar("k1", "A", 4);

        assertEquals("ATIVA", reserva.status());
        assertEquals(6, servico.disponivel("A"));
    }

    @Test
    void estoqueInsuficienteNaoAlteraOSaldoNemCriaReserva() {
        servico.cadastrarProduto("A", 3);

        assertThrows(EstoqueInsuficienteException.class, () -> servico.reservar("k1", "A", 4));

        assertEquals(3, servico.disponivel("A"));
        assertNull(servico.buscar(1));
    }

    @Test
    void produtoInexistenteDaErroClaro() {
        assertThrows(ProdutoNaoEncontradoException.class, () -> servico.reservar("k1", "X", 1));
    }

    @Test
    void quantidadeZeroOuNegativaEInvalida() {
        servico.cadastrarProduto("A", 3);

        assertThrows(IllegalArgumentException.class, () -> servico.reservar("k1", "A", 0));
        assertThrows(IllegalArgumentException.class, () -> servico.reservar("k2", "A", -2));
    }

    @Test
    void mesmaChaveComMesmoPedidoDevolveAMesmaReservaEDebitaUmaVez() {
        servico.cadastrarProduto("A", 10);

        Reserva primeira = servico.reservar("k1", "A", 4);
        Reserva repetida = servico.reservar("k1", "A", 4);

        assertEquals(primeira.id(), repetida.id());
        assertEquals(6, servico.disponivel("A"));
    }

    @Test
    void mesmaChaveComPedidoDiferenteEConflito() {
        servico.cadastrarProduto("A", 10);
        servico.reservar("k1", "A", 4);

        assertThrows(ChaveReutilizadaException.class, () -> servico.reservar("k1", "A", 5));
        assertEquals(6, servico.disponivel("A"));
    }

    @Test
    void cancelarDevolveOEstoque() {
        servico.cadastrarProduto("A", 10);
        Reserva reserva = servico.reservar("k1", "A", 4);

        assertTrue(servico.cancelar(reserva.id()));

        assertEquals(10, servico.disponivel("A"));
        assertEquals("CANCELADA", servico.buscar(reserva.id()).status());
    }

    @Test
    void cancelarDuasVezesDevolveSoUmaVez() {
        servico.cadastrarProduto("A", 10);
        Reserva reserva = servico.reservar("k1", "A", 4);

        assertTrue(servico.cancelar(reserva.id()));
        assertFalse(servico.cancelar(reserva.id()));

        assertEquals(10, servico.disponivel("A"));
    }

    @Test
    void cancelarReservaInexistenteRetornaFalso() {
        assertFalse(servico.cancelar(999));
    }

    @Test
    void cinquentaPedidosSimultaneosPara10UnidadesNuncaVendemAMais() throws Exception {
        servico.cadastrarProduto("A", 10);

        List<Callable<Boolean>> tarefas = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            String chave = "k" + i;
            tarefas.add(() -> {
                try {
                    servico.reservar(chave, "A", 1);
                    return true;
                } catch (EstoqueInsuficienteException erro) {
                    return false;
                }
            });
        }

        int sucessos = executarJuntas(tarefas);

        assertEquals(10, sucessos);
        assertEquals(0, servico.disponivel("A"));
    }

    @Test
    void variasThreadsComAMesmaChaveDebitamUmaVez() throws Exception {
        servico.cadastrarProduto("A", 10);

        List<Callable<Boolean>> tarefas = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            tarefas.add(() -> {
                servico.reservar("mesma", "A", 3);
                return true;
            });
        }

        int sucessos = executarJuntas(tarefas);

        assertEquals(20, sucessos);
        assertEquals(7, servico.disponivel("A"));
    }

    private int executarJuntas(List<Callable<Boolean>> tarefas) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tarefas.size());
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<Boolean>> futuros = new ArrayList<>();
        for (Callable<Boolean> tarefa : tarefas) {
            futuros.add(pool.submit(() -> {
                largada.await();
                return tarefa.call();
            }));
        }
        largada.countDown();
        int sucessos = 0;
        for (Future<Boolean> futuro : futuros) {
            if (futuro.get()) {
                sucessos++;
            }
        }
        pool.shutdown();
        return sucessos;
    }
}
