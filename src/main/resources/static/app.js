'use strict';

const SUIT_GLYPH = ['♣', '♦', '♥', '♠'];
const SEAT_ORDER = ['NORTH', 'EAST', 'SOUTH', 'WEST'];
const POLL_INTERVAL = 1000;

const state = {
  roomId: null,
  playerId: null,
  game: null,
  busy: false,
  errorTimer: null,
  lastVersion: null,
  lastTrickKey: null,
  collectingTrickKey: null,
  hasRenderedTrickState: false,
  showLastTrick: false
};

/* ---------- api ---------- */

async function api(method, path, body) {
  const options = { method, headers: {} };
  if (body !== undefined) {
    options.headers['Content-Type'] = 'application/json';
    options.body = JSON.stringify(body);
  }
  const response = await fetch(path, options);
  let payload = null;
  try {
    payload = await response.json();
  } catch (ignored) {
    payload = null;
  }
  if (!response.ok) {
    const message = payload && payload.error ? payload.error : 'Request failed (' + response.status + ')';
    throw new Error(message);
  }
  return payload;
}

/* ---------- session persistence ---------- */

function saveSession() {
  if (state.roomId && state.playerId) {
    localStorage.setItem('bridge.session', JSON.stringify({
      roomId: state.roomId,
      playerId: state.playerId
    }));
  }
}

function clearSession() {
  localStorage.removeItem('bridge.session');
}

function loadSession() {
  try {
    const raw = localStorage.getItem('bridge.session');
    return raw ? JSON.parse(raw) : null;
  } catch (ignored) {
    return null;
  }
}

/* ---------- lobby ---------- */

function playerName() {
  const input = document.getElementById('input-name');
  const name = input.value.trim();
  return name === '' ? 'Player' : name;
}

function rememberName() {
  localStorage.setItem('bridge.name', playerName());
}

async function startSolo() {
  rememberName();
  const result = await api('POST', '/api/games', { name: playerName() });
  enterGame(result.roomId, result.playerId, result.state);
}

async function createRoom() {
  rememberName();
  const result = await api('POST', '/api/rooms', { name: playerName() });
  enterGame(result.roomId, result.playerId, null);
}

async function joinRoom(roomId) {
  rememberName();
  const result = await api('POST', '/api/rooms/' + roomId + '/join', { name: playerName() });
  enterGame(result.roomId, result.playerId, null);
}

async function refreshRooms() {
  const rooms = await api('GET', '/api/rooms');
  const list = document.getElementById('room-list');
  list.innerHTML = '';
  if (!rooms.length) {
    const empty = document.createElement('li');
    empty.className = 'empty muted';
    empty.textContent = 'No open rooms yet.';
    list.appendChild(empty);
    return;
  }
  for (const room of rooms) {
    const item = document.createElement('li');
    item.className = 'room-item';

    const info = document.createElement('div');
    const name = document.createElement('div');
    name.className = 'room-name';
    name.textContent = room.name;
    const meta = document.createElement('div');
    meta.className = 'room-meta';
    meta.textContent = room.humans + ' player' + (room.humans === 1 ? '' : 's')
      + (room.bots ? ', ' + room.bots + ' bot' + (room.bots === 1 ? '' : 's') : '')
      + (room.started ? ' · in progress' : room.full ? ' · full' : ' · open');
    info.appendChild(name);
    info.appendChild(meta);

    const button = document.createElement('button');
    button.className = 'btn btn-small';
    button.type = 'button';
    button.textContent = 'Join';
    button.disabled = room.full || room.started;
    button.addEventListener('click', () => run(() => joinRoom(room.roomId)));

    item.appendChild(info);
    item.appendChild(button);
    list.appendChild(item);
  }
}

/* ---------- game lifecycle ---------- */

function enterGame(roomId, playerId, gameState) {
  state.roomId = roomId;
  state.playerId = playerId;
  state.game = gameState;
  state.lastVersion = null;
  saveSession();
  document.getElementById('screen-lobby').classList.add('hidden');
  document.getElementById('screen-game').classList.remove('hidden');
  document.getElementById('btn-leave').classList.remove('hidden');
  if (gameState) {
    render(gameState);
  } else {
    poll();
  }
}

async function leaveGame() {
  const roomId = state.roomId;
  const playerId = state.playerId;
  stopPolling();
  state.roomId = null;
  state.playerId = null;
  state.game = null;
  clearSession();
  document.getElementById('screen-game').classList.add('hidden');
  document.getElementById('screen-lobby').classList.remove('hidden');
  document.getElementById('btn-leave').classList.add('hidden');
  document.getElementById('room-label').classList.add('hidden');
  document.getElementById('vul-label').classList.add('hidden');
  hideError();
  if (roomId && playerId) {
    try {
      await api('POST', '/api/rooms/' + roomId + '/leave', { playerId });
    } catch (ignored) {
      /* комната могла уже исчезнуть */
    }
  }
  await run(refreshRooms);
}

async function poll() {
  if (!state.roomId) return;
  try {
    const query = state.playerId ? '?playerId=' + encodeURIComponent(state.playerId) : '';
    const game = await api('GET', '/api/rooms/' + state.roomId + '/state' + query);
    state.game = game;
    render(game);
  } catch (error) {
    if (String(error.message).includes('Room not found')) {
      await leaveGame();
      showError('That room is no longer available.');
      return;
    }
    showError(error.message);
  }
}

let pollTimer = null;

function startPolling() {
  stopPolling();
  pollTimer = setInterval(() => {
    if (!state.busy) poll();
  }, POLL_INTERVAL);
}

function stopPolling() {
  if (pollTimer) clearInterval(pollTimer);
  pollTimer = null;
}

/* ---------- rendering ---------- */

function render(game) {
  state.game = game;
  document.getElementById('room-label').classList.remove('hidden');
  document.getElementById('room-label').textContent = game.roomName;
  const vul = document.getElementById('vul-label');
  vul.classList.remove('hidden');
  vul.textContent = 'Vul: ' + game.vulnerability;

  renderSeats(game);
  renderCenter(game);
  renderDummy(game);
  renderHand(game);
  renderAuction(game);
  renderScore(game);
  renderLog(game);
  renderRoom(game);
  startPolling();
}

function seatInfo(game, seat) {
  return game.seats.find(s => s.seat === seat);
}

function renderSeats(game) {
  for (const seat of SEAT_ORDER) {
    const info = seatInfo(game, seat);
    const host = document.getElementById('seat-' + seat.toLowerCase());
    host.innerHTML = '';
    if (!info || !info.name) {
      const empty = document.createElement('div');
      empty.className = 'seat-card';
      empty.innerHTML = '<div class="seat-name muted">Empty</div>';
      host.appendChild(empty);
      continue;
    }

    const card = document.createElement('div');
    card.className = 'seat-card' + (info.current ? ' turn' : '') + (info.me ? ' me' : '');

    const name = document.createElement('div');
    name.className = 'seat-name';
    name.textContent = info.name;
    card.appendChild(name);

    const sub = document.createElement('div');
    sub.className = 'seat-sub';
    const parts = [seat];
    if (game.phase === 'PLAYING' || game.phase === 'FINISHED') {
      parts.push(info.cardsLeft + ' cards');
    }
    sub.textContent = parts.join(' · ');
    card.appendChild(sub);

    if (game.phase === 'PLAYING' || game.phase === 'FINISHED') {
      const tricks = document.createElement('div');
      tricks.className = 'seat-tricks';
      tricks.textContent = info.tricks + ' trick' + (info.tricks === 1 ? '' : 's');
      card.appendChild(tricks);
    }

    const tags = document.createElement('div');
    tags.className = 'seat-tags';
    if (info.bot) tags.appendChild(tag('Bot', 'tag-bot'));
    if (info.me) tags.appendChild(tag('You', 'tag-me'));
    if (info.declarer) tags.appendChild(tag('Declarer', 'tag-declarer'));
    if (info.dummy) tags.appendChild(tag('Dummy', 'tag-dummy'));
    if (tags.children.length) card.appendChild(tags);

    host.appendChild(card);
  }
}

function tag(text, className) {
  const element = document.createElement('span');
  element.className = 'tag ' + className;
  element.textContent = text;
  return element;
}

function renderCenter(game) {
  const area = document.getElementById('trick-area');
  const info = document.getElementById('center-info');
  info.innerHTML = '';

  const trick = game.trick;
  const lastTrick = game.lastTrick;
  const lastTrickKey = lastTrick
    ? [lastTrick.leader, lastTrick.winner, ...lastTrick.cards.map(c => c.seat + ':' + c.card.cost + ':' + c.card.suit)].join('|')
    : null;

  const isCollecting = area.classList.contains('collecting')
    && state.collectingTrickKey === lastTrickKey
    && !state.showLastTrick;
  if (!isCollecting) {
    area.innerHTML = '';
    area.classList.remove('collecting');
    state.collectingTrickKey = null;
  }

  const previousTrickKey = state.lastTrickKey;
  const isNewTrick = state.hasRenderedTrickState && lastTrickKey !== previousTrickKey;
  if (isNewTrick) {
    state.showLastTrick = false;
  }
  state.lastTrickKey = lastTrickKey;
  state.hasRenderedTrickState = true;

  const hasCurrentCards = trick && trick.cards.length > 0;
  const shouldAnimate = isNewTrick && lastTrick && !state.showLastTrick;
  const displayedTrick = shouldAnimate
    ? lastTrick
    : (state.showLastTrick || game.phase === 'FINISHED' ? lastTrick : (hasCurrentCards ? trick : null));

  if (displayedTrick && !isCollecting) {
    for (const played of displayedTrick.cards) {
      const slot = document.createElement('div');
      slot.className = 'trick-slot ' + played.seat.toLowerCase();

      const card = cardElement(played.card, { small: true, clickable: false });
      if (played.winner) card.classList.add('winner');

      const label = document.createElement('div');
      label.className = 'slot-seat';
      label.textContent = played.seat;

      slot.appendChild(card);
      slot.appendChild(label);
      area.appendChild(slot);
    }
  }

  if (shouldAnimate && !isCollecting) animateTrickCollection(area, lastTrick);

  if (game.phase === 'LOBBY') {
    info.innerHTML = '<strong>Waiting to start</strong>';
  } else if (game.phase === 'FINISHED') {
    info.innerHTML = '<strong>' + escapeHtml(game.result || 'Deal finished') + '</strong>';
  } else if (game.play) {
    info.innerHTML =
      '<strong>' + escapeHtml(game.play.contract) + '</strong> by ' + escapeHtml(game.play.declarer)// +
      //'<br>Declarer ' + game.play.declarerTricks + ' · Defenders ' + game.play.defenderTricks;
  }

  if (lastTrick) {
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'btn btn-small last-trick-button';
    button.textContent = state.showLastTrick && (game.phase !== 'FINISHED')
      ? 'Back'
      : 'View';
    button.addEventListener('click', () => {
      state.showLastTrick = !state.showLastTrick;
      renderCenter(state.game);
    });
    info.appendChild(button);
  }
}

function animateTrickCollection(area, trick) {

  const cards = Array.from(area.querySelectorAll('.trick-slot .card'));
  const winner = document.querySelector('#seat-' + trick.winner.toLowerCase() + ' .seat-card');
  if (cards.length !== trick.cards.length || !winner || typeof cards[0].animate !== 'function') return;

  const winnerBounds = winner.getBoundingClientRect();
  const targetX = winnerBounds.left + winnerBounds.width / 2;
  const targetY = winnerBounds.top + winnerBounds.height / 2;
  const areaBounds = area.getBoundingClientRect();
  const stackX = areaBounds.left + areaBounds.width / 2;
  const stackY = areaBounds.top + areaBounds.height / 2;
  const duration = 1100;
  const delay = 250;
  const key = trickKey(trick);

  area.classList.add('collecting');
  state.collectingTrickKey = key;
  cards.forEach((card, index) => {
    const bounds = card.getBoundingClientRect();
    const startX = bounds.left + bounds.width / 2;
    const startY = bounds.top + bounds.height / 2;
    const offset = (index - (cards.length - 1) / 2) * 1.5;
    const stackTransform = 'translate(' + (stackX - startX + offset) + 'px, '
      + (stackY - startY + offset) + 'px)';
    const targetTransform = 'translate(' + (targetX - startX) + 'px, '
      + (targetY - startY) + 'px)';

    card.animate([
      { transform: 'translate(0, 0) rotateY(0deg)', opacity: 1, offset: 0 },
      { transform: stackTransform + ' rotateY(0deg)', opacity: 1, offset: 0.38 },
      { transform: stackTransform + ' rotateY(90deg)', opacity: 1, offset: 0.48 },
      { transform: stackTransform + ' rotateY(180deg)', opacity: 1, offset: 0.58 },
      { transform: targetTransform + ' rotateY(180deg) scale(.75)', opacity: 1, offset: 0.84 },
      { transform: targetTransform + ' rotateY(180deg) scale(.25)', opacity: 0, offset: 1 }
    ], { duration, delay, easing: 'ease-in-out', fill: 'forwards' });
  });

  window.setTimeout(() => cards.forEach(card => card.classList.add('card-back')), delay + duration * 0.48);
  window.setTimeout(() => {
    if (state.lastTrickKey === key && state.collectingTrickKey === key && cards.every(card => card.isConnected)) {
      area.innerHTML = '';
      area.classList.remove('collecting');
      state.collectingTrickKey = null;
    }
  }, delay + duration + 30);
}

function trickKey(trick) {
  return [trick.leader, trick.winner, ...trick.cards.map(c => c.seat + ':' + c.card.cost + ':' + c.card.suit)].join('|');
}

function renderDummy(game) {
  const area = document.getElementById('dummy-area');
  const hand = document.getElementById('dummy-hand');
  const title = document.getElementById('dummy-title');
  hand.innerHTML = '';

  if (!game.dummy) {
    area.classList.add('hidden');
    return;
  }
  area.classList.remove('hidden');

  const playable = game.mySeat && game.play && game.dummy.seat === partnerOf(game.play.declarer)
    && game.mySeat === game.play.declarer && game.actions.canPlay;
  title.textContent = 'Dummy — ' + game.dummy.seat + (playable ? ' (your turn to play it)' : '');

  const cards = game.dummy.cards.slice().sort((a, b) => a.suit - b.suit || b.cost - a.cost);
  for (const card of cards) {
    const clickable = playable && card.legal;
    const element = cardElement(card, { small: true, clickable, dim: playable && !card.legal });
    if (clickable) element.addEventListener('click', () => run(() => playCard(card)));
    hand.appendChild(element);
  }
}

function partnerOf(seat) {
  const index = SEAT_ORDER.indexOf(seat);
  return index < 0 ? null : SEAT_ORDER[(index + 2) % 4];
}

function renderHand(game) {
  const host = document.getElementById('my-hand');
  const title = document.getElementById('hand-title');
  const turn = document.getElementById('turn-label');
  host.innerHTML = '';

  const me = game.mySeat;
  if (!me) {
    title.textContent = 'Spectator';
    turn.textContent = '';
    return;
  }
  title.textContent = 'Your hand — ' + me;

  const canAct = game.actions.canPlay || game.actions.canBid;
  turn.textContent = canAct ? 'Your turn' : (game.phase === 'BIDDING' ? 'Bidding…'
    : game.phase === 'PLAYING' ? 'Waiting…' : '');

  const cards = game.hand.slice().sort((a, b) => a.suit - b.suit || b.cost - a.cost);
  for (const card of cards) {
    const clickable = game.actions.canPlay && card.legal;
    const element = cardElement(card, { clickable, dim: game.actions.canPlay && !card.legal });
    if (clickable) {
      element.addEventListener('click', () => run(() => playCard(card)));
    }
    host.appendChild(element);
  }
}

function cardElement(card, options) {
  const element = document.createElement('div');
  const suit = card.suit;
  const isRed = suit === 1 || suit === 2;
  element.className = 'card ' + (isRed ? 'red' : 'black');
  if (options.small) element.classList.add('card-sm');
  if (options.clickable) element.classList.add('clickable');
  if (options.dim) element.classList.add('illegal');

  const glyph = SUIT_GLYPH[suit] || '?';

  // ранг и масть в левом верхнем углу: в веере карты перекрываются, а угол всегда виден
  const corner = document.createElement('div');
  corner.className = 'corner';
  const rank = document.createElement('div');
  rank.className = 'rank';
  rank.textContent = card.rank;
  const smallSuit = document.createElement('div');
  smallSuit.className = 'suit';
  smallSuit.textContent = glyph;
  corner.appendChild(rank);
  corner.appendChild(smallSuit);

  const bigSuit = document.createElement('div');
  bigSuit.className = 'big-suit';
  bigSuit.textContent = glyph;

  element.appendChild(corner);
  element.appendChild(bigSuit);
  element.title = card.label;
  return element;
}

function renderAuction(game) {
  const table = document.getElementById('auction-table');
  const controls = document.getElementById('bid-controls');
  const grid = document.getElementById('bid-grid');
  table.innerHTML = '';
  grid.innerHTML = '';

  const auction = game.auction;
  if (!auction) return;

  const headers = ['N', 'E', 'S', 'W'];
  for (const header of headers) {
    const cell = document.createElement('div');
    cell.className = 'auction-cell header';
    cell.textContent = header;
    table.appendChild(cell);
  }

  // первая заявка принадлежит сдатчику, поэтому его столбец сдвигает всю таблицу
  const dealerIndex = Math.max(0, SEAT_ORDER.indexOf(game.dealer));
  for (let i = 0; i < dealerIndex; i++) {
    const filler = document.createElement('div');
    filler.className = 'auction-cell';
    table.appendChild(filler);
  }

  for (const entry of auction.entries) {
    const cell = document.createElement('div');
    cell.className = 'auction-cell ' + (entry.type === 'pass' ? 'pass' : entry.type === 'contract' ? 'contract' : '');
    cell.textContent = entry.label;
    table.appendChild(cell);
  }

  if (auction.currentIndex >= 0) {
    const cell = document.createElement('div');
    cell.className = 'auction-cell pending';
    cell.textContent = '…';
    table.appendChild(cell);
  }

  document.getElementById('dealer-label').textContent = game.dealer ? 'Dealer ' + game.dealer : '';

  if (!game.actions.canBid || !auction.options.length) {
    controls.classList.add('hidden');
    return;
  }

  controls.classList.remove('hidden');
  for (const option of auction.options) {
    if (option.type !== 'contract') continue;
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'bid-btn ' + (option.suit === 1 || option.suit === 2 ? 'red' : 'black');
    button.textContent = option.label;
    button.disabled = !option.legal;
    if (option.legal) button.addEventListener('click', () => run(() => sendBid(option.label)));
    grid.appendChild(button);
  }

  for (const button of controls.querySelectorAll('[data-bid]')) {
    const label = button.dataset.bid;
    const type = { Pass: 'pass', X: 'double', XX: 'redouble' }[label];
    const option = auction.options.find(o => o.type === type);
    button.disabled = !option || !option.legal;
  }
}

function renderScore(game) {
  const panel = document.getElementById('score-panel');
  panel.innerHTML = '';

  if (!game.play && game.phase !== 'FINISHED') {
    panel.innerHTML = '<div class="muted">No contract yet.</div>';
    return;
  }

  if (game.play) {
    addScoreRow(panel, 'Contract', game.play.contract + ' by ' + game.play.declarer);
    addScoreRow(panel, 'Trump', game.play.trump);
    addScoreRow(panel, 'Declarer tricks', String(game.play.declarerTricks));
    addScoreRow(panel, 'Defender tricks', String(game.play.defenderTricks));
    addScoreRow(panel, 'Tricks remaining', String(game.play.tricksRemaining));
  }

  if (game.phase === 'FINISHED') {
    addScoreRow(panel, 'Result', game.result || '—');
  }
}

function addScoreRow(panel, label, value) {
  const row = document.createElement('div');
  row.className = 'score-row';
  const name = document.createElement('span');
  name.className = 'muted';
  name.textContent = label;
  const text = document.createElement('span');
  text.className = 'score-value';
  text.textContent = value;
  row.appendChild(name);
  row.appendChild(text);
  panel.appendChild(row);
}

function renderLog(game) {
  const list = document.getElementById('log');
  list.innerHTML = '';
  const entries = (game.log || []).slice(-40);
  for (const entry of entries) {
    const item = document.createElement('li');
    item.textContent = entry;
    list.appendChild(item);
  }
  list.scrollTop = list.scrollHeight;
}

function renderRoom(game) {
  const panel = document.getElementById('room-panel');
  panel.innerHTML = '';

  const idRow = document.createElement('div');
  idRow.className = 'muted';
  idRow.textContent = 'Room id';
  panel.appendChild(idRow);

  const id = document.createElement('div');
  id.className = 'room-id';
  id.textContent = game.roomId;
  panel.appendChild(id);

  const deal = document.createElement('div');
  deal.className = 'muted';
  deal.textContent = 'Deal ' + game.dealNumber;
  panel.appendChild(deal);

  if (game.actions.canStart) {
    const button = document.createElement('button');
    button.className = 'btn btn-primary btn-small';
    button.type = 'button';
    button.textContent = 'Start game';
    button.addEventListener('click', () => run(startGame));
    panel.appendChild(button);
  }

  if (game.actions.canNextDeal) {
    const button = document.createElement('button');
    button.className = 'btn btn-primary btn-small';
    button.type = 'button';
    button.textContent = 'Next deal';
    button.addEventListener('click', () => run(nextDeal));
    panel.appendChild(button);
  }
}

/* ---------- actions ---------- */

async function sendBid(label) {
  const game = await api('POST', '/api/rooms/' + state.roomId + '/bid', {
    playerId: state.playerId,
    bid: label
  });
  render(game);
}

async function playCard(card) {
  const game = await api('POST', '/api/rooms/' + state.roomId + '/play', {
    playerId: state.playerId,
    cost: card.cost,
    suit: card.suit
  });
  render(game);
}

async function startGame() {
  const game = await api('POST', '/api/rooms/' + state.roomId + '/start', { playerId: state.playerId });
  render(game);
}

async function nextDeal() {
  const game = await api('POST', '/api/rooms/' + state.roomId + '/next', { playerId: state.playerId });
  render(game);
}

/* ---------- helpers ---------- */

async function run(action) {
  if (state.busy) return;
  state.busy = true;
  try {
    await action();
  } catch (error) {
    showError(error.message);
  } finally {
    state.busy = false;
  }
}

function showError(message) {
  const banner = document.getElementById('banner');
  banner.textContent = message;
  banner.classList.remove('hidden');
  if (state.errorTimer) clearTimeout(state.errorTimer);
  state.errorTimer = setTimeout(hideError, 4000);
}

function hideError() {
  document.getElementById('banner').classList.add('hidden');
}

function escapeHtml(text) {
  const div = document.createElement('div');
  div.textContent = text;
  return div.innerHTML;
}

/* ---------- bootstrap ---------- */

function init() {
  document.getElementById('btn-solo').addEventListener('click', () => run(startSolo));
  document.getElementById('btn-create-room').addEventListener('click', () => run(createRoom));
  document.getElementById('btn-refresh-rooms').addEventListener('click', () => run(refreshRooms));
  document.getElementById('btn-leave').addEventListener('click', () => run(leaveGame));

  const nameInput = document.getElementById('input-name');
  nameInput.value = localStorage.getItem('bridge.name') || '';
  nameInput.addEventListener('keydown', event => {
    if (event.key === 'Enter') run(startSolo);
  });

  document.querySelectorAll('#bid-controls [data-bid]').forEach(button => {
    button.addEventListener('click', () => run(() => sendBid(button.dataset.bid)));
  });

  const session = loadSession();
  if (session && session.roomId && session.playerId) {
    state.roomId = session.roomId;
    state.playerId = session.playerId;
    document.getElementById('screen-lobby').classList.add('hidden');
    document.getElementById('screen-game').classList.remove('hidden');
    document.getElementById('btn-leave').classList.remove('hidden');
    poll();
  }

  run(refreshRooms);
}

document.addEventListener('DOMContentLoaded', init);
