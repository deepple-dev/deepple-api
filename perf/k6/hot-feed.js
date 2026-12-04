import { sleep } from 'k6';
import { GENERAL_MEMBER_START, HOT_FEED_IDS, gradeOf, pick, range } from './lib/config.js';
import * as api from './lib/feed-api.js';

const RATE = Number(__ENV.RATE || 100);
const DURATION = __ENV.DURATION || '5m';
const SILVER_MEMBERS = range(GENERAL_MEMBER_START, GENERAL_MEMBER_START + RATE * 10)
  .filter((id) => gradeOf(id) === 'SILVER')
  .slice(0, RATE * 4);

export const options = {
  scenarios: {
    hot: {
      executor: 'constant-arrival-rate',
      exec: 'hot',
      rate: RATE,
      timeUnit: '1s',
      duration: DURATION,
      preAllocatedVUs: Math.ceil(RATE / 2),
      maxVUs: RATE * 4,
    },
  },
  thresholds: {
    'http_req_duration{scenario:hot,type:api}': ['p(95)<300'],
    'http_req_failed{scenario:hot,type:api}': ['rate<0.01'],
  },
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

const liked = {};

export function hot() {
  const memberId = SILVER_MEMBERS[__VU % SILVER_MEMBERS.length];
  const feedId = pick(HOT_FEED_IDS);
  if (Math.random() < 0.3) {
    api.writeComment(memberId, feedId);
    return;
  }
  const key = `${memberId}:${feedId}`;
  if (liked[key]) {
    api.unlike(memberId, feedId);
    liked[key] = false;
    return;
  }
  api.like(memberId, feedId);
  liked[key] = true;
}

export function teardown() {
  sleep(5);
  const viewer = SILVER_MEMBERS[0];
  for (const feedId of HOT_FEED_IDS) {
    const feed = api.feedDetail(viewer, feedId);
    if (feed) {
      console.log(`hot feed ${feedId}: likeCount=${feed.likeCount} commentCount=${feed.commentCount}`);
    }
  }
}
