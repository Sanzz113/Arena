// Arena & Tabletop Hub - frontend (HTML + fetch). Sin Java ni SQL: todo pasa por la API REST.
const $ = (sel, root = document) => root.querySelector(sel);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g,
    (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const fmtDate = (iso) => new Date(iso).toLocaleString('es-ES', { dateStyle: 'medium', timeStyle: 'short' });

// ------------------------------------------------------------------ API
class ApiError extends Error {
    constructor(status, message) {
        super(message);
        this.status = status;
    }
}

async function api(method, url, body) {
    let res;
    try {
        res = await fetch(url, {
            method,
            headers: body !== undefined ? { 'Content-Type': 'application/json' } : {},
            body: body !== undefined ? JSON.stringify(body) : undefined,
        });
    } catch {
        throw new ApiError(0, 'No se pudo conectar con el servidor. Revisa tu conexión.');
    }
    if (res.status === 204) return null;
    let data = null;
    try { data = await res.json(); } catch { /* respuesta sin cuerpo */ }
    if (!res.ok) throw new ApiError(res.status, data?.mensaje || `Error inesperado (${res.status})`);
    return data;
}

// ------------------------------------------------------------------ UI helpers
function toast(message, isError = false) {
    const el = document.createElement('div');
    el.className = 'toast' + (isError ? ' error' : '');
    el.textContent = message;
    $('#toasts').append(el);
    setTimeout(() => el.remove(), 4200);
}

const content = $('#content');
const setLoading = () => { content.innerHTML = '<div class="state"><div class="spinner"></div>Cargando…</div>'; };
const setFailure = (msg, retry) => {
    content.innerHTML = `<div class="state"><p>⚠️ ${esc(msg)}</p><button class="btn" id="retry">Reintentar</button></div>`;
    $('#retry').addEventListener('click', retry);
};

// ------------------------------------------------------------------ diálogo genérico
const dlg = $('#dialog');
let primaryAction = null;
let bodyHandler = null;

$('#dialog-form').addEventListener('submit', (e) => { e.preventDefault(); if (primaryAction) primaryAction(); });
$('#dialog-close').addEventListener('click', () => dlg.close());
$('#dialog-body').addEventListener('click', (e) => {
    const target = e.target.closest('[data-action]');
    if (target && bodyHandler) bodyHandler(target);
});

function setDialogError(msg) {
    const el = $('#dialog-error');
    el.textContent = msg || '';
    el.hidden = !msg;
}

function openDialog(title, bodyHtml, buttons = [], handler = null) {
    $('#dialog-title').textContent = title;
    $('#dialog-body').innerHTML = bodyHtml;
    setDialogError('');
    bodyHandler = handler;
    primaryAction = null;
    const foot = $('#dialog-foot');
    foot.innerHTML = '';
    for (const b of buttons) {
        const el = document.createElement('button');
        el.type = 'button';
        el.className = 'btn ' + (b.cls || '');
        el.textContent = b.label;
        el.addEventListener('click', () => b.onClick(el));
        foot.append(el);
        if (b.primary) primaryAction = () => b.onClick(el);
    }
    if (!dlg.open) dlg.showModal();
}

async function busy(button, fn) {
    if (button) button.disabled = true;
    try { return await fn(); } finally { if (button) button.disabled = false; }
}

// ------------------------------------------------------------------ formularios
function fieldHtml(f, value) {
    const v = value ?? '';
    let input;
    if (f.type === 'select') {
        input = `<select name="${f.name}" ${f.required ? 'required' : ''}>
            <option value="">— Selecciona —</option>
            ${f.options.map((o) => `<option value="${esc(o.value)}" ${String(o.value) === String(v) ? 'selected' : ''}>${esc(o.label)}</option>`).join('')}
        </select>`;
    } else {
        const extra = f.type === 'number' ? `min="${f.min ?? 0}"` : '';
        input = `<input name="${f.name}" type="${f.type}" value="${esc(v)}" ${extra} ${f.required ? 'required' : ''} autocomplete="off">`;
    }
    return `<label>${esc(f.label)}${input}</label>`;
}

function readForm(fields) {
    const out = {};
    for (const f of fields) {
        const raw = $(`#dialog-body [name="${f.name}"]`).value.trim();
        if (raw === '') out[f.name] = null;
        else if (f.type === 'number' || f.type === 'select' && f.numeric) out[f.name] = Number(raw);
        else out[f.name] = raw;
    }
    return out;
}

// ------------------------------------------------------------------ CRUD simples (jugadores, salas, material)
const ENTITIES = {
    jugadores: {
        title: 'Jugadores', singular: 'jugador', url: 'api/jugadores',
        columns: [{ key: 'nick', label: 'Nick' }, { key: 'email', label: 'Email' }],
        fields: [
            { name: 'nick', label: 'Nick', type: 'text', required: true },
            { name: 'email', label: 'Email', type: 'email', required: true },
        ],
    },
    salas: {
        title: 'Salas', singular: 'sala', url: 'api/salas',
        columns: [{ key: 'nombre', label: 'Nombre' }, { key: 'aforo', label: 'Aforo' }],
        fields: [
            { name: 'nombre', label: 'Nombre', type: 'text', required: true },
            { name: 'aforo', label: 'Aforo máximo', type: 'number', min: 1, required: true },
        ],
    },
    material: {
        title: 'Material', singular: 'material', url: 'api/material',
        columns: [{ key: 'nombre', label: 'Nombre' }, { key: 'stockTotal', label: 'Stock total' },
            { key: 'stockDisponible', label: 'Disponible' }],
        fields: [
            { name: 'nombre', label: 'Nombre', type: 'text', required: true },
            { name: 'stockTotal', label: 'Stock total', type: 'number', min: 0, required: true },
        ],
    },
};

async function renderEntity(key) {
    const cfg = ENTITIES[key];
    const rows = await api('GET', cfg.url);
    if (rows.length === 0) {
        content.innerHTML = `<div class="state">Todavía no hay ${esc(cfg.title.toLowerCase())}. Crea el primero con «Nuevo».</div>`;
        return;
    }
    content.innerHTML = `<div class="table-wrap"><table>
        <thead><tr>${cfg.columns.map((c) => `<th>${esc(c.label)}</th>`).join('')}<th></th></tr></thead>
        <tbody>${rows.map((r) => `<tr>
            ${cfg.columns.map((c) => `<td>${esc(r[c.key])}</td>`).join('')}
            <td class="row-actions">
                <button class="btn small" data-edit="${r.id}">Editar</button>
                <button class="btn small danger" data-del="${r.id}">Eliminar</button>
            </td></tr>`).join('')}
        </tbody></table></div>`;
    content.querySelectorAll('[data-edit]').forEach((b) =>
        b.addEventListener('click', () => openEntityForm(key, rows.find((r) => r.id === Number(b.dataset.edit)))));
    content.querySelectorAll('[data-del]').forEach((b) =>
        b.addEventListener('click', () => deleteEntity(key, Number(b.dataset.del))));
}

function openEntityForm(key, row) {
    const cfg = ENTITIES[key];
    const html = cfg.fields.map((f) => fieldHtml(f, row?.[f.name])).join('');
    const save = async (btn) => {
        try {
            await busy(btn, () => api(row ? 'PUT' : 'POST', row ? `${cfg.url}/${row.id}` : cfg.url, readForm(cfg.fields)));
            dlg.close();
            toast(row ? 'Cambios guardados' : 'Creado correctamente');
            load();
        } catch (e) { setDialogError(e.message); }
    };
    openDialog(`${row ? 'Editar' : 'Nuevo'} ${cfg.singular}`, html, [
        { label: 'Cancelar', onClick: () => dlg.close() },
        { label: 'Guardar', cls: 'primary', primary: true, onClick: save },
    ]);
}

async function deleteEntity(key, id) {
    const cfg = ENTITIES[key];
    if (!confirm(`¿Eliminar este ${cfg.singular}? Esta acción no se puede deshacer.`)) return;
    try {
        await api('DELETE', `${cfg.url}/${id}`);
        toast('Eliminado correctamente');
        load();
    } catch (e) { toast(e.message, true); }
}

// ------------------------------------------------------------------ torneos
async function renderTorneos() {
    const torneos = await api('GET', 'api/torneos');
    if (torneos.length === 0) {
        content.innerHTML = '<div class="state">No hay torneos todavía. Crea el primero con «Nuevo».</div>';
        return;
    }
    content.innerHTML = `<div class="grid">${torneos.map((t) => {
        const pct = Math.min(100, Math.round((t.inscritos / t.maxParticipantes) * 100));
        return `<article class="card">
            <div class="card-top"><h3>${esc(t.nombre)}</h3><span class="badge ${t.estado}">${esc(t.estado.replace('_', ' '))}</span></div>
            <div class="meta">
                <span>🎲 ${esc(t.juego)}</span>
                <span>📅 ${esc(fmtDate(t.fecha))} · ${t.duracionMin} min</span>
                <span>📍 ${esc(t.salaNombre)}</span>
                <span>👥 ${t.inscritos}/${t.maxParticipantes} inscritos (${t.plazasLibres} plazas libres)</span>
            </div>
            <div class="bar" role="progressbar" aria-valuenow="${pct}" aria-valuemin="0" aria-valuemax="100"><span style="width:${pct}%"></span></div>
            <div class="actions">
                <button class="btn small primary" data-detail="${t.id}">Gestionar</button>
                <button class="btn small" data-edit="${t.id}" ${t.estado !== 'PROGRAMADO' ? 'disabled' : ''}>Editar</button>
                <button class="btn small danger" data-del="${t.id}">Eliminar</button>
            </div>
        </article>`;
    }).join('')}</div>`;
    content.querySelectorAll('[data-detail]').forEach((b) =>
        b.addEventListener('click', () => openDetalle(Number(b.dataset.detail))));
    content.querySelectorAll('[data-edit]').forEach((b) =>
        b.addEventListener('click', () => openTorneoForm(torneos.find((t) => t.id === Number(b.dataset.edit)))));
    content.querySelectorAll('[data-del]').forEach((b) =>
        b.addEventListener('click', async () => {
            if (!confirm('¿Eliminar el torneo con sus inscripciones y reservas de material?')) return;
            try {
                await api('DELETE', `api/torneos/${b.dataset.del}`);
                toast('Torneo eliminado');
                load();
            } catch (e) { toast(e.message, true); }
        }));
}

async function openTorneoForm(torneo) {
    let salas;
    try { salas = await api('GET', 'api/salas'); } catch (e) { toast(e.message, true); return; }
    const fields = [
        { name: 'nombre', label: 'Nombre del torneo', type: 'text', required: true },
        { name: 'juego', label: 'Juego', type: 'text', required: true },
        { name: 'fecha', label: 'Fecha y hora', type: 'datetime-local', required: true },
        { name: 'duracionMin', label: 'Duración (minutos)', type: 'number', min: 15, required: true },
        { name: 'maxParticipantes', label: 'Máx. participantes', type: 'number', min: 2, required: true },
        {
            name: 'salaId', label: 'Sala', type: 'select', numeric: true, required: true,
            options: salas.map((s) => ({ value: s.id, label: `${s.nombre} (aforo ${s.aforo})` })),
        },
    ];
    const values = torneo ? { ...torneo, fecha: torneo.fecha.slice(0, 16) } : { duracionMin: 120, maxParticipantes: 8 };
    const html = `${fieldHtml(fields[0], values.nombre)}${fieldHtml(fields[1], values.juego)}
        <div class="form-row">${fieldHtml(fields[2], values.fecha)}${fieldHtml(fields[3], values.duracionMin)}</div>
        <div class="form-row">${fieldHtml(fields[4], values.maxParticipantes)}${fieldHtml(fields[5], values.salaId)}</div>`;
    const save = async (btn) => {
        try {
            await busy(btn, () => api(torneo ? 'PUT' : 'POST', torneo ? `api/torneos/${torneo.id}` : 'api/torneos', readForm(fields)));
            dlg.close();
            toast(torneo ? 'Torneo actualizado' : 'Torneo creado');
            load();
        } catch (e) { setDialogError(e.message); }
    };
    openDialog(torneo ? 'Editar torneo' : 'Nuevo torneo', html, [
        { label: 'Cancelar', onClick: () => dlg.close() },
        { label: 'Guardar', cls: 'primary', primary: true, onClick: save },
    ]);
}

async function openDetalle(id) {
    let detalle, jugadores, materiales;
    try {
        [detalle, jugadores, materiales] = await Promise.all([
            api('GET', `api/torneos/${id}/detalle`), api('GET', 'api/jugadores'), api('GET', 'api/material')]);
    } catch (e) { toast(e.message, true); return; }

    const draw = () => {
        const t = detalle.torneo;
        const programado = t.estado === 'PROGRAMADO';
        const inscritosIds = new Set(detalle.jugadores.map((j) => j.id));
        const libres = jugadores.filter((j) => !inscritosIds.has(j.id));
        const enTorneo = (mid) => detalle.material.find((m) => m.materialId === mid)?.cantidad ?? 0;

        const body = `
            <div class="meta">
                <span><span class="badge ${t.estado}">${esc(t.estado.replace('_', ' '))}</span></span>
                <span>🎲 ${esc(t.juego)} · 📍 ${esc(t.salaNombre)}</span>
                <span>📅 ${esc(fmtDate(t.fecha))} · ${t.duracionMin} min</span>
            </div>

            <div>
                <p class="subhead">Jugadores inscritos (${t.inscritos}/${t.maxParticipantes})</p>
                ${detalle.jugadores.length === 0 ? '<p class="empty">Nadie inscrito todavía.</p>' :
                `<ul class="list">${detalle.jugadores.map((j) => `<li><span>${esc(j.nick)}</span>
                    ${programado ? `<button type="button" class="btn small danger" data-action="desinscribir" data-id="${j.id}">Quitar</button>` : ''}</li>`).join('')}</ul>`}
                ${programado ? `<div class="inline-form" style="margin-top:.6rem">
                    <select id="sel-jugador" aria-label="Jugador">
                        <option value="">— Jugador —</option>
                        ${libres.map((j) => `<option value="${j.id}">${esc(j.nick)}</option>`).join('')}
                    </select>
                    <button type="button" class="btn primary small" data-action="inscribir">Inscribir</button></div>` : ''}
            </div>

            <div>
                <p class="subhead">Material reservado</p>
                ${detalle.material.length === 0 ? '<p class="empty">Sin material asignado.</p>' :
                `<ul class="list">${detalle.material.map((m) => `<li><span>${esc(m.materialNombre)} × ${m.cantidad}</span>
                    ${programado ? `<button type="button" class="btn small danger" data-action="quitar-material" data-id="${m.materialId}">Quitar</button>` : ''}</li>`).join('')}</ul>`}
                ${programado ? `<div class="inline-form" style="margin-top:.6rem">
                    <select id="sel-material" aria-label="Material">
                        <option value="">— Material —</option>
                        ${materiales.map((m) => `<option value="${m.id}">${esc(m.nombre)} (disp. ${m.stockDisponible + enTorneo(m.id)})</option>`).join('')}
                    </select>
                    <input id="qty-material" type="number" min="1" value="1" aria-label="Cantidad">
                    <button type="button" class="btn primary small" data-action="asignar">Asignar</button></div>` : ''}
            </div>`;

        const buttons = [{ label: 'Cerrar', onClick: () => dlg.close() }];
        if (t.estado === 'PROGRAMADO') {
            buttons.unshift({ label: 'Cancelar torneo', cls: 'danger', onClick: (b) => act(b, () => cambiarEstado('CANCELADO')) });
            buttons.unshift({ label: 'Iniciar torneo', cls: 'primary', onClick: (b) => act(b, () => cambiarEstado('EN_CURSO')) });
        } else if (t.estado === 'EN_CURSO') {
            buttons.unshift({ label: 'Cancelar torneo', cls: 'danger', onClick: (b) => act(b, () => cambiarEstado('CANCELADO')) });
            buttons.unshift({ label: 'Finalizar torneo', cls: 'primary', onClick: (b) => act(b, () => cambiarEstado('FINALIZADO')) });
        }
        openDialog(t.nombre, body, buttons, handleAction);
    };

    const cambiarEstado = (estado) => api('PUT', `api/torneos/${id}/estado`, { estado });

    const act = async (button, fn) => {
        try {
            detalle = await busy(button, fn);
            materiales = await api('GET', 'api/material');
            draw();
            toast('Operación realizada');
        } catch (e) { setDialogError(e.message); }
    };

    const handleAction = (el) => {
        const action = el.dataset.action;
        if (action === 'inscribir') {
            const jugadorId = Number($('#sel-jugador').value);
            if (!jugadorId) return setDialogError('Selecciona un jugador');
            act(el, () => api('POST', `api/torneos/${id}/inscripciones`, { jugadorId }));
        } else if (action === 'desinscribir') {
            act(el, () => api('DELETE', `api/torneos/${id}/inscripciones/${el.dataset.id}`));
        } else if (action === 'asignar') {
            const materialId = Number($('#sel-material').value);
            const cantidad = Number($('#qty-material').value);
            if (!materialId) return setDialogError('Selecciona un material');
            if (!Number.isInteger(cantidad) || cantidad < 1) return setDialogError('La cantidad debe ser un entero positivo');
            act(el, () => api('PUT', `api/torneos/${id}/material`, { materialId, cantidad }));
        } else if (action === 'quitar-material') {
            act(el, () => api('DELETE', `api/torneos/${id}/material/${el.dataset.id}`));
        }
    };

    dlg.addEventListener('close', load, { once: true });
    draw();
}

// ------------------------------------------------------------------ navegación
const TABS = {
    torneos: { title: 'Torneos', btn: '+ Nuevo torneo', render: renderTorneos, create: () => openTorneoForm(null) },
    jugadores: { title: 'Jugadores', btn: '+ Nuevo jugador', render: () => renderEntity('jugadores'), create: () => openEntityForm('jugadores') },
    salas: { title: 'Salas', btn: '+ Nueva sala', render: () => renderEntity('salas'), create: () => openEntityForm('salas') },
    material: { title: 'Material', btn: '+ Nuevo material', render: () => renderEntity('material'), create: () => openEntityForm('material') },
};
let currentTab = 'torneos';

async function load() {
    const tab = TABS[currentTab];
    $('#section-title').textContent = tab.title;
    $('#btn-new').textContent = tab.btn;
    // Solo mostramos el spinner si no hay contenido previo (evita parpadeos al recargar)
    if (!content.firstElementChild) setLoading();
    try {
        await tab.render();
    } catch (e) {
        setFailure(e.message, load);
    }
}

document.querySelectorAll('.tabs button').forEach((btn) => btn.addEventListener('click', () => {
    currentTab = btn.dataset.tab;
    document.querySelectorAll('.tabs button').forEach((b) => b.setAttribute('aria-selected', String(b === btn)));
    content.innerHTML = '';
    load();
}));
$('#btn-new').addEventListener('click', () => TABS[currentTab].create());

load();
