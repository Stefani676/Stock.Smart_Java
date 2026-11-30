import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class StockSmart {
    static Scanner sc = new Scanner(System.in);
    static Estoque estoque = new Estoque();
    static PainelAlertas painel = new PainelAlertas();
    static Reposicao reposicao = new Reposicao();
    static String responsavel;

    public static void main(String[] args) {
        carregarDados();
        estoque.adicionarObservador(painel);
        estoque.adicionarObservador(reposicao);
        estoque.verificarTodos();

        System.out.println("\n===== STOCKSMART - Controle de Estoque =====");
        responsavel = lerTexto("Nome do responsável: ");

        int op;
        do {
            painel.exibir();
            System.out.println("1 - Listar produtos");
            System.out.println("2 - Pesquisar produto");
            System.out.println("3 - Cadastrar produto");
            System.out.println("4 - Registrar entrada");
            System.out.println("5 - Registrar saída");
            System.out.println("6 - Desativar produto");
            System.out.println("7 - Histórico de movimentações");
            System.out.println("8 - Relatórios");
            System.out.println("9 - Lista de reposição");
            System.out.println("0 - Sair");
            op = lerInt("Opção: ");

            try {
                switch (op) {
                    case 1: listar(estoque.getProdutos()); break;
                    case 2: pesquisar(); break;
                    case 3: cadastrar(); break;
                    case 4: entrada(); break;
                    case 5: saida(); break;
                    case 6: desativar(); break;
                    case 7: historico(); break;
                    case 8: relatorios(); break;
                    case 9: reposicao.exibir(); break;
                    case 0: System.out.println("Até mais!"); break;
                    default: System.out.println("Opção inválida.");
                }
            } catch (DateTimeParseException e) {
                System.out.println("Erro: data inválida, use dd/mm/aaaa.");
            } catch (RuntimeException e) {
                System.out.println("Erro: " + e.getMessage());
            }
        } while (op != 0);
    }

    static void listar(List<Produto> lista) {
        if (lista.isEmpty()) {
            System.out.println("Nenhum produto encontrado.");
        }
        for (Produto p : lista) {
            System.out.println(p);
        }
    }

    static void pesquisar() {
        String termo = lerTexto("Nome ou código: ").toLowerCase();
        List<Produto> resultado = new ArrayList<>();
        for (Produto p : estoque.getProdutos()) {
            if (p.getCodigo().equalsIgnoreCase(termo) || p.getNome().toLowerCase().contains(termo)) {
                resultado.add(p);
            }
        }
        listar(resultado);
    }

    static void cadastrar() {
        int tipo = lerInt("Tipo (1-Alimento, 2-Vestuário, 3-Eletrônico): ");
        String codigo = lerTexto("Código: ").toUpperCase();
        String nome = lerTexto("Nome: ");
        double preco = lerDouble("Preço: ");
        int qtd = lerInt("Quantidade inicial: ");
        int minimo = lerInt("Quantidade mínima: ");

        Produto p;
        if (tipo == 1) {
            LocalDate validade = LocalDate.parse(lerTexto("Validade (dd/mm/aaaa): "), DateTimeFormatter.ofPattern("dd/MM/yyyy"));
            p = new Alimento(codigo, nome, preco, qtd, minimo, validade);
        } else if (tipo == 2) {
            p = new Vestuario(codigo, nome, preco, qtd, minimo, lerTexto("Tamanho: "), lerTexto("Cor: "));
        } else if (tipo == 3) {
            p = new Eletronico(codigo, nome, preco, qtd, minimo, lerInt("Garantia (meses): "));
        } else {
            System.out.println("Tipo inválido.");
            return;
        }
        estoque.cadastrar(p);
        System.out.println("Produto cadastrado!");
    }

    static void entrada() {
        Produto p = estoque.buscar(lerTexto("Código do produto: "));
        int qtd = lerInt("Quantidade recebida: ");
        estoque.registrarEntrada(p, qtd, responsavel);
        System.out.println("Entrada registrada. Estoque atual: " + p.getQuantidade());
    }

    static void saida() {
        Produto p = estoque.buscar(lerTexto("Código do produto: "));
        System.out.println("Disponível: " + p.getQuantidade());
        int t = lerInt("Tipo (1-Venda, 2-Retirada interna, 3-Perda): ");
        if (t < 1 || t > 3) {
            System.out.println("Tipo inválido.");
            return;
        }
        int qtd = lerInt("Quantidade: ");
        estoque.registrarSaida(p, qtd, TipoMovimentacao.values()[t], responsavel);
        System.out.println("Saída registrada. Estoque atual: " + p.getQuantidade());
    }

    static void desativar() {
        Produto p = estoque.buscar(lerTexto("Código do produto: "));
        estoque.desativar(p);
        System.out.println(p.getNome() + " foi desativado. O histórico foi mantido.");
    }

    static void historico() {
        if (estoque.getHistorico().isEmpty()) {
            System.out.println("Nenhuma movimentação registrada.");
        }
        for (Movimentacao m : estoque.getHistorico()) {
            System.out.println(m);
        }
    }

    static void relatorios() {
        System.out.println("\n--- Estoque baixo ou esgotado ---");
        for (Produto p : estoque.getProdutos()) {
            if (p.isAtivo() && p.isEstoqueBaixo()) {
                System.out.println(p);
            }
        }

        System.out.println("\n--- Total de saídas por produto ---");
        for (Produto p : estoque.getProdutos()) {
            int total = 0;
            for (Movimentacao m : estoque.getHistorico()) {
                if (m.getProduto() == p && m.getTipo() != TipoMovimentacao.ENTRADA) {
                    total += m.getQuantidade();
                }
            }
            if (total > 0) {
                System.out.printf("%-25s %d un.%n", p.getNome(), total);
            }
        }

        System.out.println("\n--- Verificação dos produtos ---");
        double valorTotal = 0;
        for (Produto p : estoque.getProdutos()) {
            if (p.isAtivo()) {
                System.out.printf("%-25s %s%n", p.getNome(), p.verificar());
                valorTotal += p.getPreco() * p.getQuantidade();
            }
        }
        System.out.printf("%nValor total em estoque: R$ %.2f%n", valorTotal);
    }

    static void carregarDados() {
        LocalDate hoje = LocalDate.now();
        estoque.cadastrar(new Alimento("A001", "Arroz 5kg", 27.90, 40, 10, hoje.plusMonths(8)));
        estoque.cadastrar(new Alimento("A002", "Feijão 1kg", 8.49, 30, 10, hoje.plusMonths(6)));
        estoque.cadastrar(new Alimento("A003", "Leite 1L", 5.29, 60, 24, hoje.plusDays(5)));
        estoque.cadastrar(new Alimento("A004", "Iogurte 170g", 3.19, 8, 6, hoje.minusDays(2)));
        estoque.cadastrar(new Vestuario("V001", "Camiseta Básica", 39.90, 20, 5, "M", "Preta"));
        estoque.cadastrar(new Vestuario("V002", "Meia Esportiva", 12.00, 15, 10, "39-43", "Branca"));
        estoque.cadastrar(new Eletronico("E001", "Fone Bluetooth", 129.90, 10, 3, 12));
        estoque.cadastrar(new Eletronico("E002", "Carregador USB-C", 59.90, 15, 5, 6));

        estoque.registrarSaida(estoque.buscar("A002"), 22, TipoMovimentacao.VENDA, "Sistema");
        estoque.registrarSaida(estoque.buscar("A003"), 38, TipoMovimentacao.VENDA, "Sistema");
        estoque.registrarSaida(estoque.buscar("V002"), 7, TipoMovimentacao.VENDA, "Sistema");
        estoque.registrarSaida(estoque.buscar("E001"), 10, TipoMovimentacao.VENDA, "Sistema");
        estoque.registrarSaida(estoque.buscar("A004"), 2, TipoMovimentacao.PERDA, "Sistema");
    }

    static String lerTexto(String msg) {
        System.out.print(msg);
        return sc.nextLine().trim();
    }

    static int lerInt(String msg) {
        while (true) {
            try {
                return Integer.parseInt(lerTexto(msg));
            } catch (NumberFormatException e) {
                System.out.println("Digite um número inteiro.");
            }
        }
    }

    static double lerDouble(String msg) {
        while (true) {
            try {
                return Double.parseDouble(lerTexto(msg).replace(",", "."));
            } catch (NumberFormatException e) {
                System.out.println("Digite um valor válido.");
            }
        }
    }
}

abstract class Produto {
    private String codigo;
    private String nome;
    private double preco;
    private int quantidade;
    private int quantidadeMinima;
    private boolean ativo = true;

    public Produto(String codigo, String nome, double preco, int quantidade, int quantidadeMinima) {
        if (preco < 0 || quantidade < 0 || quantidadeMinima < 0) {
            throw new IllegalArgumentException("Preço e quantidades não podem ser negativos.");
        }
        this.codigo = codigo;
        this.nome = nome;
        this.preco = preco;
        this.quantidade = quantidade;
        this.quantidadeMinima = quantidadeMinima;
    }

    public void adicionarEstoque(int qtd) {
        if (qtd <= 0) {
            throw new IllegalArgumentException("A quantidade deve ser maior que zero.");
        }
        quantidade += qtd;
    }

    public void removerEstoque(int qtd) {
        if (qtd <= 0) {
            throw new IllegalArgumentException("A quantidade deve ser maior que zero.");
        }
        if (qtd > quantidade) {
            throw new IllegalArgumentException("Estoque insuficiente. Disponível: " + quantidade);
        }
        quantidade -= qtd;
    }

    public boolean isEstoqueBaixo() {
        return quantidade <= quantidadeMinima;
    }

    public boolean isEsgotado() {
        return quantidade == 0;
    }

    public String getSituacao() {
        if (!ativo) return "DESATIVADO";
        if (isEsgotado()) return "ESGOTADO";
        if (isEstoqueBaixo()) return "BAIXO";
        return "OK";
    }

    public abstract String getCategoria();

    public abstract String verificar();

    @Override
    public String toString() {
        return String.format("[%s] %-20s %-11s R$ %7.2f | Qtd: %3d | Mín: %3d | %s",
                codigo, nome, getCategoria(), preco, quantidade, quantidadeMinima, getSituacao());
    }

    public String getCodigo() { return codigo; }
    public String getNome() { return nome; }
    public double getPreco() { return preco; }
    public int getQuantidade() { return quantidade; }
    public int getQuantidadeMinima() { return quantidadeMinima; }
    public boolean isAtivo() { return ativo; }
    public void desativar() { ativo = false; }
}

class Alimento extends Produto {
    private LocalDate validade;

    public Alimento(String codigo, String nome, double preco, int qtd, int minimo, LocalDate validade) {
        super(codigo, nome, preco, qtd, minimo);
        this.validade = validade;
    }

    @Override
    public String getCategoria() {
        return "Alimento";
    }

    @Override
    public String verificar() {
        long dias = ChronoUnit.DAYS.between(LocalDate.now(), validade);
        if (dias < 0) return "VENCIDO!";
        if (dias <= 7) return "Vence em " + dias + " dia(s)";
        return "Validade OK";
    }
}

class Vestuario extends Produto {
    private String tamanho;
    private String cor;

    public Vestuario(String codigo, String nome, double preco, int qtd, int minimo, String tamanho, String cor) {
        super(codigo, nome, preco, qtd, minimo);
        this.tamanho = tamanho;
        this.cor = cor;
    }

    @Override
    public String getCategoria() {
        return "Vestuário";
    }

    @Override
    public String verificar() {
        if (tamanho.isEmpty() || cor.isEmpty()) return "Falta tamanho ou cor";
        return "Tamanho " + tamanho + ", cor " + cor;
    }
}

class Eletronico extends Produto {
    private int garantiaMeses;

    public Eletronico(String codigo, String nome, double preco, int qtd, int minimo, int garantiaMeses) {
        super(codigo, nome, preco, qtd, minimo);
        this.garantiaMeses = garantiaMeses;
    }

    @Override
    public String getCategoria() {
        return "Eletrônico";
    }

    @Override
    public String verificar() {
        if (garantiaMeses < 3) return "Garantia abaixo de 90 dias";
        return "Garantia de " + garantiaMeses + " meses";
    }
}

enum TipoMovimentacao {
    ENTRADA, VENDA, RETIRADA_INTERNA, PERDA
}

class Movimentacao {
    private Produto produto;
    private TipoMovimentacao tipo;
    private int quantidade;
    private int saldo;
    private String responsavel;
    private LocalDateTime data = LocalDateTime.now();

    public Movimentacao(Produto produto, TipoMovimentacao tipo, int quantidade, String responsavel) {
        this.produto = produto;
        this.tipo = tipo;
        this.quantidade = quantidade;
        this.responsavel = responsavel;
        this.saldo = produto.getQuantidade();
    }

    @Override
    public String toString() {
        return String.format("%s | %-16s | %-20s | Qtd: %3d | Saldo: %3d | %s",
                data.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),
                tipo, produto.getNome(), quantidade, saldo, responsavel);
    }

    public Produto getProduto() { return produto; }
    public TipoMovimentacao getTipo() { return tipo; }
    public int getQuantidade() { return quantidade; }
    public int getSaldo() { return saldo; }
    public String getResponsavel() { return responsavel; }
    public LocalDateTime getData() { return data; }
}

interface EstoqueObserver {
    void atualizar(Produto produto);
}

class PainelAlertas implements EstoqueObserver {
    private Map<String, String> alertas = new LinkedHashMap<>();

    @Override
    public void atualizar(Produto p) {
        if (!p.isAtivo() || !p.isEstoqueBaixo()) {
            alertas.remove(p.getCodigo());
        } else if (p.isEsgotado()) {
            alertas.put(p.getCodigo(), "[ESGOTADO] " + p.getNome());
        } else {
            alertas.put(p.getCodigo(), "[ESTOQUE BAIXO] " + p.getNome() + " - " + p.getQuantidade()
                    + " un. (mínimo " + p.getQuantidadeMinima() + ")");
        }
    }

    public java.util.Collection<String> getAlertas() { return alertas.values(); }

    public void exibir() {
        System.out.println("\n---------- ALERTAS ----------");
        if (alertas.isEmpty()) {
            System.out.println("Nenhum alerta.");
        }
        for (String a : alertas.values()) {
            System.out.println(a);
        }
        System.out.println("-----------------------------");
    }
}

class Reposicao implements EstoqueObserver {
    private List<Produto> lista = new ArrayList<>();

    @Override
    public void atualizar(Produto p) {
        if (p.isAtivo() && p.isEstoqueBaixo()) {
            if (!lista.contains(p)) {
                lista.add(p);
            }
        } else {
            lista.remove(p);
        }
    }

    public List<Produto> getLista() { return lista; }

    public int quantidadeSugerida(Produto p) {
        return Math.max(1, p.getQuantidadeMinima() * 2 - p.getQuantidade());
    }

    public void exibir() {
        System.out.println("\n--- Lista de reposição ---");
        if (lista.isEmpty()) {
            System.out.println("Nada para repor.");
        }
        for (Produto p : lista) {
            int comprar = Math.max(1, p.getQuantidadeMinima() * 2 - p.getQuantidade());
            System.out.printf("%-20s atual: %3d | comprar: %3d un.%n", p.getNome(), p.getQuantidade(), comprar);
        }
    }
}

class Estoque {
    private List<Produto> produtos = new ArrayList<>();
    private List<Movimentacao> historico = new ArrayList<>();
    private List<EstoqueObserver> observadores = new ArrayList<>();

    public void adicionarObservador(EstoqueObserver o) {
        observadores.add(o);
    }

    public void notificar(Produto p) {
        for (EstoqueObserver o : observadores) {
            o.atualizar(p);
        }
    }

    public void verificarTodos() {
        for (Produto p : produtos) {
            notificar(p);
        }
    }

    public void cadastrar(Produto p) {
        for (Produto existente : produtos) {
            if (existente.getCodigo().equalsIgnoreCase(p.getCodigo())) {
                throw new IllegalArgumentException("Já existe um produto com o código " + p.getCodigo());
            }
        }
        produtos.add(p);
        notificar(p);
    }

    public Produto buscar(String codigo) {
        for (Produto p : produtos) {
            if (p.getCodigo().equalsIgnoreCase(codigo)) {
                return p;
            }
        }
        throw new IllegalArgumentException("Produto não encontrado.");
    }

    public void registrarEntrada(Produto p, int qtd, String responsavel) {
        verificarAtivo(p);
        p.adicionarEstoque(qtd);
        historico.add(new Movimentacao(p, TipoMovimentacao.ENTRADA, qtd, responsavel));
        notificar(p);
    }

    public void registrarSaida(Produto p, int qtd, TipoMovimentacao tipo, String responsavel) {
        verificarAtivo(p);
        p.removerEstoque(qtd);
        historico.add(new Movimentacao(p, tipo, qtd, responsavel));
        notificar(p);
    }

    public void desativar(Produto p) {
        verificarAtivo(p);
        p.desativar();
        notificar(p);
    }

    private void verificarAtivo(Produto p) {
        if (!p.isAtivo()) {
            throw new IllegalStateException("O produto " + p.getNome() + " está desativado.");
        }
    }

    public List<Produto> getProdutos() { return produtos; }
    public List<Movimentacao> getHistorico() { return historico; }
}
