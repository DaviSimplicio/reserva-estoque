package dev.davi.estoque;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class ServicoDeReserva {

    private static final String CHAVE_DUPLICADA = "23505";

    private final BancoDeDados banco;

    public ServicoDeReserva(BancoDeDados banco) {
        this.banco = banco;
    }

    public void cadastrarProduto(String sku, int quantidade) {
        String sql = "MERGE INTO estoque (sku, disponivel) KEY (sku) VALUES (?, ?)";
        try (Connection conexao = banco.abrir(); PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, sku);
            comando.setInt(2, quantidade);
            comando.executeUpdate();
        } catch (SQLException erro) {
            throw new IllegalStateException("Falha ao cadastrar produto", erro);
        }
    }

    public int disponivel(String sku) {
        try (Connection conexao = banco.abrir()) {
            return lerDisponivel(conexao, sku);
        } catch (SQLException erro) {
            throw new IllegalStateException("Falha ao consultar estoque", erro);
        }
    }

    public Reserva reservar(String chave, String sku, int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade deve ser maior que zero");
        }
        try {
            return tentarReservar(chave, sku, quantidade);
        } catch (SQLException erro) {
            if (CHAVE_DUPLICADA.equals(erro.getSQLState())) {
                return reservaExistente(chave, sku, quantidade);
            }
            throw new IllegalStateException("Falha ao reservar", erro);
        }
    }

    public boolean cancelar(long idReserva) {
        try (Connection conexao = banco.abrir()) {
            conexao.setAutoCommit(false);
            try {
                Reserva reserva = buscarPorId(conexao, idReserva);
                if (reserva == null) {
                    conexao.rollback();
                    return false;
                }
                String sql = "UPDATE reserva SET status = 'CANCELADA' WHERE id = ? AND status = 'ATIVA'";
                try (PreparedStatement comando = conexao.prepareStatement(sql)) {
                    comando.setLong(1, idReserva);
                    if (comando.executeUpdate() == 0) {
                        conexao.rollback();
                        return false;
                    }
                }
                devolver(conexao, reserva.sku(), reserva.quantidade());
                conexao.commit();
                return true;
            } catch (SQLException erro) {
                conexao.rollback();
                throw erro;
            }
        } catch (SQLException erro) {
            throw new IllegalStateException("Falha ao cancelar", erro);
        }
    }

    public Reserva buscar(long idReserva) {
        try (Connection conexao = banco.abrir()) {
            return buscarPorId(conexao, idReserva);
        } catch (SQLException erro) {
            throw new IllegalStateException("Falha ao buscar reserva", erro);
        }
    }

    private Reserva tentarReservar(String chave, String sku, int quantidade) throws SQLException {
        try (Connection conexao = banco.abrir()) {
            conexao.setAutoCommit(false);
            try {
                Reserva existente = buscarPorChave(conexao, chave);
                if (existente != null) {
                    conexao.rollback();
                    return conferir(existente, sku, quantidade);
                }
                debitar(conexao, sku, quantidade);
                long id = inserirReserva(conexao, chave, sku, quantidade);
                conexao.commit();
                return new Reserva(id, chave, sku, quantidade, "ATIVA");
            } catch (SQLException | RuntimeException erro) {
                conexao.rollback();
                throw erro;
            }
        }
    }

    private Reserva reservaExistente(String chave, String sku, int quantidade) {
        try (Connection conexao = banco.abrir()) {
            Reserva existente = buscarPorChave(conexao, chave);
            if (existente == null) {
                throw new IllegalStateException("A chave duplicada nao foi encontrada");
            }
            return conferir(existente, sku, quantidade);
        } catch (SQLException erro) {
            throw new IllegalStateException("Falha ao reler a reserva", erro);
        }
    }

    private Reserva conferir(Reserva existente, String sku, int quantidade) {
        if (!existente.sku().equals(sku) || existente.quantidade() != quantidade) {
            throw new ChaveReutilizadaException(existente.chave());
        }
        return existente;
    }

    private void debitar(Connection conexao, String sku, int quantidade) throws SQLException {
        String sql = "UPDATE estoque SET disponivel = disponivel - ? WHERE sku = ? AND disponivel >= ?";
        try (PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setInt(1, quantidade);
            comando.setString(2, sku);
            comando.setInt(3, quantidade);
            if (comando.executeUpdate() == 0) {
                if (!produtoExiste(conexao, sku)) {
                    throw new ProdutoNaoEncontradoException(sku);
                }
                throw new EstoqueInsuficienteException(sku, quantidade);
            }
        }
    }

    private void devolver(Connection conexao, String sku, int quantidade) throws SQLException {
        String sql = "UPDATE estoque SET disponivel = disponivel + ? WHERE sku = ?";
        try (PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setInt(1, quantidade);
            comando.setString(2, sku);
            comando.executeUpdate();
        }
    }

    private long inserirReserva(Connection conexao, String chave, String sku, int quantidade) throws SQLException {
        String sql = "INSERT INTO reserva (chave, sku, quantidade, status) VALUES (?, ?, ?, 'ATIVA')";
        try (PreparedStatement comando = conexao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            comando.setString(1, chave);
            comando.setString(2, sku);
            comando.setInt(3, quantidade);
            comando.executeUpdate();
            try (ResultSet chaves = comando.getGeneratedKeys()) {
                chaves.next();
                return chaves.getLong(1);
            }
        }
    }

    private boolean produtoExiste(Connection conexao, String sku) throws SQLException {
        try (PreparedStatement comando = conexao.prepareStatement("SELECT 1 FROM estoque WHERE sku = ?")) {
            comando.setString(1, sku);
            try (ResultSet resultado = comando.executeQuery()) {
                return resultado.next();
            }
        }
    }

    private int lerDisponivel(Connection conexao, String sku) throws SQLException {
        try (PreparedStatement comando = conexao.prepareStatement("SELECT disponivel FROM estoque WHERE sku = ?")) {
            comando.setString(1, sku);
            try (ResultSet resultado = comando.executeQuery()) {
                if (!resultado.next()) {
                    throw new ProdutoNaoEncontradoException(sku);
                }
                return resultado.getInt(1);
            }
        }
    }

    private Reserva buscarPorChave(Connection conexao, String chave) throws SQLException {
        return buscar(conexao, "SELECT id, chave, sku, quantidade, status FROM reserva WHERE chave = ?", chave);
    }

    private Reserva buscarPorId(Connection conexao, long id) throws SQLException {
        return buscar(conexao, "SELECT id, chave, sku, quantidade, status FROM reserva WHERE id = ?", id);
    }

    private Reserva buscar(Connection conexao, String sql, Object parametro) throws SQLException {
        try (PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setObject(1, parametro);
            try (ResultSet r = comando.executeQuery()) {
                if (!r.next()) {
                    return null;
                }
                return new Reserva(r.getLong(1), r.getString(2), r.getString(3), r.getInt(4), r.getString(5));
            }
        }
    }
}
