import http from 'k6/http';
import { check } from 'k6';
import { BASE_URL } from './config.js';
import { tokenOf } from './session.js';

function params(memberId, name, extraHeaders = {}) {
  return {
    headers: {
      Authorization: `Bearer ${tokenOf(memberId)}`,
      'Content-Type': 'application/json',
      ...extraHeaders,
    },
    tags: { name, type: 'api' },
  };
}

function ok(res, name, statuses = [200]) {
  check(res, { [`${name} ok`]: (r) => statuses.includes(r.status) });
  return statuses.includes(res.status);
}

export function homeFeeds(memberId, cursor) {
  const query = cursor ? `?cursor=${encodeURIComponent(cursor)}` : '';
  const res = http.get(`${BASE_URL}/feeds${query}`, params(memberId, 'GET /feeds'));
  if (!ok(res, 'GET /feeds')) {
    return { feeds: [], nextCursor: null, hasMore: false };
  }
  return res.json();
}

export function feedDetail(memberId, feedId) {
  const res = http.get(`${BASE_URL}/feeds/${feedId}`, params(memberId, 'GET /feeds/{id}'));
  return ok(res, 'GET /feeds/{id}') ? res.json() : null;
}

export function comments(memberId, feedId, cursor) {
  const query = cursor ? `?cursor=${encodeURIComponent(cursor)}` : '';
  const res = http.get(
    `${BASE_URL}/feeds/${feedId}/comments${query}`,
    params(memberId, 'GET /feeds/{id}/comments'),
  );
  return ok(res, 'GET /feeds/{id}/comments') ? res.json() : { comments: [] };
}

export function replies(memberId, commentId) {
  const res = http.get(
    `${BASE_URL}/comments/${commentId}/replies`,
    params(memberId, 'GET /comments/{id}/replies'),
  );
  ok(res, 'GET /comments/{id}/replies');
}

export function like(memberId, feedId) {
  const res = http.put(`${BASE_URL}/feeds/${feedId}/like`, null, params(memberId, 'PUT /feeds/{id}/like'));
  ok(res, 'PUT /feeds/{id}/like', [200, 204]);
}

export function unlike(memberId, feedId) {
  const res = http.del(`${BASE_URL}/feeds/${feedId}/like`, null, params(memberId, 'DELETE /feeds/{id}/like'));
  ok(res, 'DELETE /feeds/{id}/like', [200, 204]);
}

export function writeComment(memberId, feedId) {
  const res = http.post(
    `${BASE_URL}/feeds/${feedId}/comments`,
    JSON.stringify({ content: `k6 comment ${Date.now()}`, parentCommentId: null }),
    params(memberId, 'POST /feeds/{id}/comments'),
  );
  ok(res, 'POST /feeds/{id}/comments', [200, 201]);
}

export function vote(memberId, feedId, optionId) {
  const res = http.post(`${BASE_URL}/feeds/${feedId}/votes`, JSON.stringify({ optionId }), {
    ...params(memberId, 'POST /feeds/{id}/votes'),
    responseCallback: http.expectedStatuses({ min: 200, max: 299 }, 409),
  });
  ok(res, 'POST /feeds/{id}/votes', [200, 201, 204, 409]);
}

export function publish(memberId) {
  const key = `k6-${memberId}-${Date.now()}-${Math.random().toString(36).slice(2)}`;
  const res = http.post(
    `${BASE_URL}/feeds`,
    JSON.stringify({
      type: 'TEXT',
      content: `k6 feed ${Date.now()}`,
      textPosition: { x: 0.5, y: 0.5, rotation: 0, scale: 1 },
      backgroundId: 1 + Math.floor(Math.random() * 9),
    }),
    params(memberId, 'POST /feeds', { 'Idempotency-Key': key }),
  );
  ok(res, 'POST /feeds', [200, 201]);
}
