// Comunicação entre a interface e o servidor Java (WebServer.java)

let estado = { produtos: [], alertas: [], reposicao: [], historico: [], valorTotal: 0 };

const $ = (sel) => document.querySelector(sel);
const moeda = (v) => v.toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
const esc = (s) => String(s).replace(/[&<>"']/g, (c) =>
    ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const TIPOS = { ENTRADA: "Entrada", VENDA: "Venda", RETIRADA_INTERNA: "Retirada interna", PERDA: "Perda" };

// ---------- API ----------

async function carregar() {
    const resp = await fetch("/api/estado");
    estado = await resp.json();
    renderizar();
}

async function enviar(acao, dados) {
    dados.responsavel = $("#responsavel").value.trim();
    const resp = await fetch("/api/" + acao, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams(dados),
    });
    const json = await resp.json();
    if (resp.ok) {
        mostrarToast(json.mensagem);
        await carregar();
        return true;
    }
    mostrarToast(json.erro, true);
    return false;
}

// ---------- Renderização ----------

function renderizar() {
    const ativos = estado.produtos.filter((p) => p.ativo);

    // KPIs
    $("#kpi-ativos").textContent = ativos.length;
    $("#kpi-unidades").textContent = ativos.reduce((s, p) => s + p.quantidade, 0);
    $("#kpi-valor").textContent = moeda(estado.valorTotal);
    $("#kpi-alertas").textContent = estado.alertas.length;

    // Alertas
    $("#lista-alertas").innerHTML = estado.alertas.length
        ? estado.alertas.map((a) =>
            `<li class="${a.startsWith("[ESGOTADO]") ? "esgotado" : ""}">${esc(a)}</li>`).join("")
        : `<li class="nenhum">Nenhum alerta.</li>`;

    // Reposição
    $("#tabela-reposicao").innerHTML = estado.reposicao.length
        ? estado.reposicao.map((r) => `
            <tr>
                <td>${esc(r.nome)}</td>
                <td class="num">${r.atual}</td>
                <td class="num"><strong>${r.comprar}</strong></td>
                <td class="acoes"><button class="btn pequeno" data-repor="${esc(r.codigo)}" data-qtd="${r.comprar}">Repor</button></td>
            </tr>`).join("")
        : `<tr><td colspan="4" class="vazio">Nada para repor.</td></tr>`;

    renderizarProdutos();

    // Selects de produtos ativos (Movimentar)
    document.querySelectorAll(".select-produtos").forEach((sel) => {
        const atual = sel.value;
        sel.innerHTML = ativos.map((p) =>
            `<option value="${esc(p.codigo)}">${esc(p.codigo)} — ${esc(p.nome)}</option>`).join("");
        if (ativos.some((p) => p.codigo === atual)) sel.value = atual;
    });
    atualizarDisponivel();

    // Histórico (mais recente primeiro)
    $("#tabela-historico").innerHTML = estado.historico.length
        ? [...estado.historico].reverse().map((m) => `
            <tr>
                <td>${esc(m.data)}</td>
                <td><span class="selo ${m.tipo}">${TIPOS[m.tipo]}</span></td>
                <td>${esc(m.produto)}</td>
                <td class="num">${m.quantidade}</td>
                <td class="num">${m.saldo}</td>
                <td>${esc(m.responsavel)}</td>
            </tr>`).join("")
        : `<tr><td colspan="6" class="vazio">Nenhuma movimentação registrada.</td></tr>`;

    // Relatórios
    const baixos = ativos.filter((p) => p.situacao === "BAIXO" || p.situacao === "ESGOTADO");
    $("#rel-baixo").innerHTML = baixos.length
        ? baixos.map((p) => `<li><span>${esc(p.nome)} <small>(${p.quantidade}/${p.minimo})</small></span>
                              <span class="selo ${p.situacao}">${p.situacao}</span></li>`).join("")
        : `<li class="nenhum">Nenhum produto com estoque baixo.</li>`;

    const comSaida = estado.produtos.filter((p) => p.totalSaidas > 0)
        .sort((a, b) => b.totalSaidas - a.totalSaidas);
    const max = Math.max(1, ...comSaida.map((p) => p.totalSaidas));
    $("#rel-saidas").innerHTML = comSaida.length
        ? comSaida.map((p) => `
            <div class="barra">
                <span>${esc(p.nome)}</span>
                <div class="trilho"><div class="preenchido" style="width:${(p.totalSaidas / max) * 100}%"></div></div>
                <span class="valor">${p.totalSaidas} un.</span>
            </div>`).join("")
        : `<p class="vazio">Nenhuma saída registrada.</p>`;

    $("#rel-verificacao").innerHTML = ativos.map((p) => `
        <tr><td>${esc(p.nome)}</td><td class="${ehAviso(p.verificacao) ? "aviso" : ""}">${esc(p.verificacao)}</td></tr>`).join("");
    $("#rel-valor").textContent = moeda(estado.valorTotal);
}

function ehAviso(v) {
    return v.includes("VENCIDO") || v.startsWith("Vence em") || v.startsWith("Falta") || v.includes("abaixo");
}

function renderizarProdutos() {
    const termo = $("#busca").value.trim().toLowerCase();
    const lista = estado.produtos.filter((p) =>
        !termo || p.codigo.toLowerCase() === termo || p.nome.toLowerCase().includes(termo));

    $("#tabela-produtos").innerHTML = lista.length
        ? lista.map((p) => `
            <tr class="${p.ativo ? "" : "inativo"}">
                <td class="codigo">${esc(p.codigo)}</td>
                <td>${esc(p.nome)}</td>
                <td>${esc(p.categoria)}</td>
                <td class="num">${moeda(p.preco)}</td>
                <td class="num">${p.quantidade}</td>
                <td class="num">${p.minimo}</td>
                <td><span class="selo ${p.situacao}">${p.situacao}</span></td>
                <td class="${ehAviso(p.verificacao) ? "aviso" : ""}">${esc(p.verificacao)}</td>
                <td class="acoes">${p.ativo
                    ? `<button class="btn pequeno" data-mov="${esc(p.codigo)}">Movimentar</button>
                       <button class="btn pequeno perigo" data-desativar="${esc(p.codigo)}">Desativar</button>`
                    : ""}</td>
            </tr>`).join("")
        : `<tr><td colspan="9" class="vazio">Nenhum produto encontrado.</td></tr>`;
}

function atualizarDisponivel() {
    const cod = $("#form-saida select[name=codigo]").value;
    const p = estado.produtos.find((x) => x.codigo === cod);
    $("#disponivel-saida").textContent = p ? `Disponível: ${p.quantidade} un.` : "";
}

// ---------- Interações ----------

function abrirAba(nome) {
    document.querySelectorAll(".aba").forEach((b) => b.classList.toggle("ativa", b.dataset.aba === nome));
    document.querySelectorAll(".secao").forEach((s) => s.classList.toggle("ativa", s.id === nome));
}

let timerToast;
function mostrarToast(msg, erro = false) {
    const t = $("#toast");
    t.textContent = msg;
    t.classList.toggle("erro", erro);
    t.hidden = false;
    clearTimeout(timerToast);
    timerToast = setTimeout(() => (t.hidden = true), 3500);
}

document.querySelectorAll(".aba").forEach((b) => b.addEventListener("click", () => abrirAba(b.dataset.aba)));
$("#busca").addEventListener("input", renderizarProdutos);
$("#form-saida select[name=codigo]").addEventListener("change", atualizarDisponivel);

// Responsável fica salvo no navegador
$("#responsavel").value = localStorage.getItem("responsavel") || "";
$("#responsavel").addEventListener("input", (e) => localStorage.setItem("responsavel", e.target.value));

// Campos extras conforme o tipo de produto
$("#tipo-produto").addEventListener("change", (e) => {
    document.querySelectorAll(".extra").forEach((d) => (d.hidden = d.dataset.tipo !== e.target.value));
});

function ligarFormulario(id, acao) {
    const form = $(id);
    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        const ok = await enviar(acao, Object.fromEntries(new FormData(form)));
        if (ok) {
            const codigo = form.querySelector("select[name=codigo]")?.value;
            form.reset();
            if (codigo) form.querySelector("select[name=codigo]").value = codigo;
            $("#tipo-produto").dispatchEvent(new Event("change"));
            atualizarDisponivel();
        }
    });
}
ligarFormulario("#form-entrada", "entrada");
ligarFormulario("#form-saida", "saida");
ligarFormulario("#form-cadastro", "cadastrar");

// Botões dentro das tabelas
document.addEventListener("click", async (e) => {
    const alvo = e.target.closest("button");
    if (!alvo) return;

    if (alvo.dataset.desativar) {
        if (alvo.dataset.confirmar) {
            await enviar("desativar", { codigo: alvo.dataset.desativar });
        } else {
            alvo.dataset.confirmar = "1";
            alvo.textContent = "Confirmar?";
        }
    } else if (alvo.dataset.mov) {
        abrirAba("movimentar");
        document.querySelectorAll(".select-produtos").forEach((s) => (s.value = alvo.dataset.mov));
        atualizarDisponivel();
    } else if (alvo.dataset.repor) {
        await enviar("entrada", { codigo: alvo.dataset.repor, quantidade: alvo.dataset.qtd });
    }
});

carregar().catch(() => mostrarToast("Não foi possível conectar ao servidor Java.", true));
