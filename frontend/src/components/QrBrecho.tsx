import { useEffect, useRef, useState } from "react";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { QRCodeSVG } from "qrcode.react";
import { ArrowUpRight, Copy, Download } from "lucide-react";
import { api, fotoAnuncio, type Anuncio } from "../services/anuncios";

type LojaPublica = { id: number; nome: string; descricao?: string; logoUrl?: string };
type Catalogo = { content: Anuncio[]; last: boolean };

function usarConsulta<T>(endereco: string, privada = false) {
  const [estado, setEstado] = useState<{ dados?: T; erro?: string }>({});
  const [tentativa, setTentativa] = useState(0);
  useEffect(() => {
    let ativo = true;
    setEstado({});
    api<T>(endereco, {}, privada)
      .then(dados => { if (ativo) setEstado({ dados }); })
      .catch((erro: Error) => { if (ativo) setEstado({ erro: erro.message }); });
    return () => { ativo = false; };
  }, [endereco, privada, tentativa]);
  return { ...estado, repetir: () => setTentativa(n => n + 1) };
}

export function QrBrecho() {
  const { dados: loja, erro, repetir } = usarConsulta<LojaPublica>("/lojas/me", true);
  const qr = useRef<SVGSVGElement>(null);
  const [aviso, setAviso] = useState("");
  if (erro) return <section className="form-card"><p role="alert">{erro}</p><button onClick={repetir}>Tentar novamente</button></section>;
  if (!loja) return <p role="status">Carregando o QR do brechó…</p>;

  const lojaId = loja.id;
  const rota = "/brechos/" + lojaId;
  const base = import.meta.env.VITE_PUBLIC_SITE_URL || "https://isac-brecho.vercel.app";
  const endereco = new URL(rota, base).href;

  function baixar() {
    if (!qr.current) return;
    const blob = new Blob([new XMLSerializer().serializeToString(qr.current)], { type: "image/svg+xml;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = "isac-brecho-" + lojaId + ".svg";
    link.click();
    window.setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  async function copiar() {
    try {
      await navigator.clipboard.writeText(endereco);
      setAviso("Link copiado.");
    } catch {
      setAviso("Selecione o endereço abaixo para copiá-lo manualmente.");
    }
  }

  return <section className="brecho-qr" aria-labelledby="titulo-qr-brecho">
    <header className="brecho-qr-intro">
      <p className="eyebrow">CATÁLOGO PÚBLICO</p>
      <h1 id="titulo-qr-brecho">QR do meu brechó</h1>
      <p>Mostre na sua banca. Quem escanear abre o catálogo da sua loja pelo celular.</p>
    </header>
    <figure className="brecho-qr-ticket">
      <figcaption><span>Catálogo de</span><strong>{loja.nome}</strong></figcaption>
      <QRCodeSVG ref={qr} value={endereco} size={240} marginSize={4} level="M" bgColor="#ffffff" fgColor="#000000" title={"QR do brechó " + loja.nome} />
      <p>Aponte a câmera para ver as peças.</p>
    </figure>
    <div className="brecho-qr-share">
      <label htmlFor="brecho-url">Endereço público do brechó</label>
      <div className="brecho-qr-link">
        <input id="brecho-url" className="brecho-url" value={endereco} readOnly onFocus={e => e.target.select()} />
        <button type="button" className="brecho-qr-copy" onClick={copiar} aria-label="Copiar link"><Copy size={18} aria-hidden /></button>
      </div>
      <div className="brecho-qr-actions">
        <button type="button" className="btn" onClick={baixar}><Download size={18} aria-hidden /> Baixar QR para imprimir</button>
        <Link className="brecho-qr-preview" to={rota}>Abrir catálogo <ArrowUpRight size={18} aria-hidden /></Link>
      </div>
      {aviso && <p className="brecho-qr-feedback" role="status">{aviso}</p>}
    </div>
  </section>;
}

const moeda = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });

export function CatalogoBrecho() {
  const { id } = useParams();
  if (!id || !/^[1-9]\d{0,18}$/.test(id)) return <section className="form-card">
    <h1>Brechó não encontrado</h1><Link to="/brechos">Ver outros brechós</Link>
  </section>;
  return <PecasDoBrecho key={id} id={id} />;
}

function PecasDoBrecho({ id }: { id: string }) {
  const [search, setSearch] = useSearchParams();
  const pagina = /^\d{1,7}$/.test(search.get("pagina") ?? "") ? Number(search.get("pagina")) : 0;
  const loja = usarConsulta<LojaPublica>("/lojas/" + encodeURIComponent(id ?? ""));
  const catalogo = usarConsulta<Catalogo>("/lojas/" + encodeURIComponent(id ?? "") + "/catalogo?page=" + pagina);
  const erro = loja.erro ?? catalogo.erro;
  if (erro) return <section className="form-card"><p role="alert">{erro}</p><button onClick={() => { loja.repetir(); catalogo.repetir(); }}>Tentar novamente</button><p><Link to="/brechos">Ver outros brechós</Link></p></section>;
  if (!loja.dados || !catalogo.dados) return <p role="status">Carregando o catálogo…</p>;

  return <section>
    <div className="page-heading">
      {loja.dados.logoUrl && <img className="brecho-logo" src={fotoAnuncio(loja.dados.logoUrl)} alt="" />}
      <p className="eyebrow">BRECHÓ PARCEIRO</p>
      <h1>{loja.dados.nome}</h1>
      <p>{loja.dados.descricao || "Confira as peças disponíveis neste brechó."}</p>
    </div>
    {!catalogo.dados.content.length && <p role="status">{pagina ? "Nenhuma peça nesta página." : "Este brechó ainda não tem peças disponíveis."}</p>}
    <div className="product-grid">
      {catalogo.dados.content.map(peca => <article className="product" key={peca.id}>
        <Link to={"/peca/" + peca.id}>
          {peca.imagens[0] && <div className="product-image"><img src={fotoAnuncio(peca.imagens[0])} alt="" loading="lazy" /></div>}
          <h3>{peca.titulo}</h3>
        </Link>
        <strong>{moeda.format(peca.preco)}</strong>
      </article>)}
    </div>
    <div className="brecho-acoes">
      {pagina > 0 && <button className="text-button" onClick={() => setSearch({ pagina: String(pagina - 1) })}>Página anterior</button>}
      {!catalogo.dados.last && <button className="text-button" onClick={() => setSearch({ pagina: String(pagina + 1) })}>Próxima página</button>}
    </div>
  </section>;
}
