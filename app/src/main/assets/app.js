let state = {};
let lastTracksSignature = "";
let lastRenderedTab = null;
const $ = id => document.getElementById(id);

function fmt(ms) {
  const total = Math.floor(Math.max(0, Number(ms) || 0) / 1000);
  return Math.floor(total / 60) + ":" + String(total % 60).padStart(2, "0");
}

function setImage(id, source) {
  const image = $(id);
  if (!image) return;
  if (source) {
    if (image.getAttribute("src") !== source) image.src = source;
    image.style.visibility = "visible";
  } else {
    if (image.hasAttribute("src")) image.removeAttribute("src");
    image.style.visibility = "visible";
  }
}

function update(nextState) {
  state = nextState || state;
  const playing = !!state.playing;
  const title = state.title || "PulseMP3";
  const artist = state.artist || "Escolha uma música";

  ["miniTitle", "title", "lockTitle"].forEach(id => {
    if ($(id)) $(id).textContent = title;
  });
  ["miniArtist", "artist", "lockArtist"].forEach(id => {
    if ($(id)) $(id).textContent = artist;
  });
  ["miniPlay", "play", "lockPlay"].forEach(id => {
    if ($(id)) $(id).textContent = playing ? "Ⅱ" : "▶";
  });

  setImage("miniCover", state.artwork);
  setImage("art", state.artwork);
  setImage("lockCover", state.artwork);

  if ($("count")) {
    $("count").textContent = (state.total || 0).toLocaleString("pt-BR") + " músicas no aparelho";
  }
  ["elapsed", "lockElapsed"].forEach(id => {
    if ($(id)) $(id).textContent = fmt(state.position);
  });
  ["total", "lockTotal"].forEach(id => {
    if ($(id)) $(id).textContent = fmt(state.duration);
  });

  const progress = state.duration > 0 ? state.position / state.duration * 1000 : 0;
  ["seek", "lockSeek"].forEach(id => {
    const slider = $(id);
    if (slider && document.activeElement !== slider) slider.value = progress;
  });
  if ($("miniProgress")) $("miniProgress").style.width = progress / 10 + "%";
  if ($("favorite")) $("favorite").textContent = state.favorite ? "♥" : "♡";
  if ($("shuffle")) $("shuffle").classList.toggle("selected", !!state.shuffle);
  if ($("repeat")) $("repeat").textContent = state.repeat === 2 ? "↻¹" : "↻";

  if ($("tracks")) renderTracks();
  if ($("tabs")) renderTabs();

  if ($("tabTitle")) $("tabTitle").textContent = state.tab || "Músicas";
  if ($("date")) {
    $("date").textContent = new Date().toLocaleDateString("pt-BR", {
      weekday: "long", day: "numeric", month: "long"
    });
  }
  if ($("clock")) {
    $("clock").textContent = new Date().toLocaleTimeString("pt-BR", {
      hour: "2-digit", minute: "2-digit"
    });
  }
}

function renderTracks() {
  const container = $("tracks");
  const tracks = Array.isArray(state.tracks) ? state.tracks : [];
  const signature = tracks.map(track => [track.id, track.title, track.artist, track.album, track.duration, track.artwork].join("|")).join(";");
  if (signature === lastTracksSignature) return;
  lastTracksSignature = signature;
  container.replaceChildren();
  if (!tracks.length) {
    const empty = document.createElement("div");
    empty.className = "empty";
    empty.textContent = "Nenhuma faixa encontrada.";
    container.append(empty);
    return;
  }

  tracks.forEach((track, index) => {
    const row = document.createElement("button");
    row.type = "button";
    row.className = "track";
    row.setAttribute("aria-label", "Reproduzir " + track.title);
    const cover = document.createElement("img");
    cover.className = "cover";
    cover.alt = "";
    if (track.artwork) cover.src = track.artwork;

    const info = document.createElement("span");
    info.className = "trackinfo";
    const name = document.createElement("span");
    name.className = "tracktitle";
    name.textContent = track.title || "Faixa sem título";
    const sub = document.createElement("span");
    sub.className = "sub";
    sub.textContent = [track.artist, track.album].filter(Boolean).join(" · ");
    info.append(name, sub);

    const duration = document.createElement("span");
    duration.className = "duration";
    duration.textContent = fmt(track.duration);
    row.append(cover, info, duration);
    row.addEventListener("click", () => Native.play(index));
    container.append(row);
  });
}

function renderTabs() {
  const container = $("tabs");
  if (state.tab === lastRenderedTab) return;
  lastRenderedTab = state.tab;
  container.replaceChildren();
  ["Músicas", "Álbuns", "Artistas", "Pastas", "Favoritas", "Playlists"].forEach(tab => {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "chip" + (state.tab === tab ? " active" : "");
    button.textContent = tab;
    button.addEventListener("click", () => Native.tab(tab));
    container.append(button);
  });
}

function showQueue() {
  const old = $("queueOverlay");
  if (old) old.remove();

  const overlay = document.createElement("div");
  overlay.id = "queueOverlay";
  overlay.className = "queue-overlay";
  const panel = document.createElement("section");
  panel.className = "queue-panel";
  const header = document.createElement("header");
  header.className = "queue-header";
  const heading = document.createElement("strong");
  heading.textContent = "Fila de reprodução";
  const close = document.createElement("button");
  close.className = "plain";
  close.type = "button";
  close.textContent = "✕";
  close.addEventListener("click", () => overlay.remove());
  header.append(heading, close);
  panel.append(header);

  (state.tracks || []).forEach((track, index) => {
    const item = document.createElement("button");
    item.type = "button";
    item.className = "queue-item";
    const name = document.createElement("span");
    name.textContent = track.title || "Faixa sem título";
    const artistName = document.createElement("small");
    artistName.textContent = track.artist || "Artista desconhecido";
    item.append(name, artistName);
    item.addEventListener("click", () => {
      Native.play(index);
      overlay.remove();
    });
    panel.append(item);
  });
  overlay.addEventListener("click", event => {
    if (event.target === overlay) overlay.remove();
  });
  overlay.append(panel);
  document.body.append(overlay);
}

window.updatePulse = update;
window.showQueue = showQueue;
window.addEventListener("DOMContentLoaded", () => {
  if (window.Native && Native.ready) Native.ready();
});
