import { GENERAL_MEMBER_START, HEAVY_BLOCKER_IDS, HEAVY_LIKER_IDS, pick } from './lib/config.js';
import * as api from './lib/feed-api.js';

const PROFILE = __ENV.PROFILE || 'smoke';
const TARGET = Number(__ENV.TARGET || 150);
const EXTRA = (__ENV.EXTRA || '').split(',').filter(Boolean);

const PROFILES = {
  smoke: { warmup: '30s', stages: [{ target: 5, duration: '1m' }] },
  load: {
    warmup: '2m',
    stages: [
      { target: TARGET, duration: '2m' },
      { target: TARGET, duration: '10m' },
    ],
  },
  stress: {
    warmup: '2m',
    stages: [
      { target: TARGET, duration: '3m' },
      { target: TARGET * 2, duration: '5m' },
      { target: TARGET * 3, duration: '5m' },
      { target: TARGET * 4, duration: '5m' },
    ],
  },
  soak: {
    warmup: '2m',
    stages: [
      { target: TARGET, duration: '2m' },
      { target: TARGET, duration: '70m' },
    ],
  },
};

const profile = PROFILES[PROFILE];
const warmupSeconds = parseDuration(profile.warmup);
const mainSeconds = profile.stages.reduce((sum, stage) => sum + parseDuration(stage.duration), 0);
const peak = Math.max(...profile.stages.map((stage) => stage.target));

const scenarios = {
  warmup: {
    executor: 'constant-arrival-rate',
    exec: 'browse',
    rate: Math.max(1, Math.ceil(peak / 5)),
    timeUnit: '1s',
    duration: profile.warmup,
    preAllocatedVUs: 20,
    maxVUs: 200,
  },
  main: {
    executor: 'ramping-arrival-rate',
    exec: 'browse',
    startTime: profile.warmup,
    startRate: 1,
    timeUnit: '1s',
    stages: profile.stages,
    preAllocatedVUs: Math.ceil(peak / 2),
    maxVUs: peak * 4,
  },
  heavy: {
    executor: 'constant-arrival-rate',
    exec: 'heavyUsers',
    startTime: profile.warmup,
    rate: 2,
    timeUnit: '1s',
    duration: `${mainSeconds}s`,
    preAllocatedVUs: 4,
    maxVUs: 20,
  },
};

if (EXTRA.includes('publish-burst')) {
  scenarios.publishBurst = {
    executor: 'constant-arrival-rate',
    exec: 'publishBurst',
    startTime: `${warmupSeconds + Math.floor(mainSeconds / 3)}s`,
    rate: Number(__ENV.PUBLISH_RATE || 20),
    timeUnit: '1s',
    duration: `${Math.floor(mainSeconds / 3)}s`,
    preAllocatedVUs: 20,
    maxVUs: 200,
  };
}

export const options = {
  scenarios,
  thresholds: {
    'http_req_duration{scenario:main,type:api}': ['p(95)<300'],
    'http_req_failed{scenario:main,type:api}': ['rate<0.01'],
  },
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

const MAX_REMEMBERED_FEEDS = 60;
const feedsSeen = new Map();

function memberOfVu() {
  return GENERAL_MEMBER_START + __VU;
}

function remember(feeds) {
  for (const feed of feeds) {
    feedsSeen.delete(feed.feedId);
    feedsSeen.set(feed.feedId, feed);
  }
  while (feedsSeen.size > MAX_REMEMBERED_FEEDS) {
    feedsSeen.delete(feedsSeen.keys().next().value);
  }
}

function knownFeed(memberId) {
  if (feedsSeen.size === 0) {
    remember(api.homeFeeds(memberId).feeds);
  }
  return feedsSeen.size > 0 ? pick([...feedsSeen.values()]) : null;
}

function scrollHome(memberId) {
  const pages = 1 + Math.floor(Math.random() * 3);
  let cursor = null;
  for (let i = 0; i < pages; i++) {
    const page = api.homeFeeds(memberId, cursor);
    remember(page.feeds);
    if (!page.hasMore) {
      return;
    }
    cursor = page.nextCursor;
  }
}

function readComments(memberId) {
  const feed = knownFeed(memberId);
  if (!feed) {
    return;
  }
  const page = api.comments(memberId, feed.feedId);
  if (page.hasMore && Math.random() < 0.3) {
    api.comments(memberId, feed.feedId, page.nextCursor);
  }
  const withReplies = (page.comments || []).find((comment) => comment.replyCount > 0);
  if (withReplies && Math.random() < 0.3) {
    api.replies(memberId, withReplies.commentId);
  }
}

function toggleLike(memberId) {
  const feed = knownFeed(memberId);
  if (!feed) {
    return;
  }
  if (feed.isLiked) {
    api.unlike(memberId, feed.feedId);
    feed.isLiked = false;
    return;
  }
  api.like(memberId, feed.feedId);
  feed.isLiked = true;
}

function votePoll(memberId) {
  const polls = [...feedsSeen.values()].filter(
    (feed) => feed.poll && feed.poll.myOptionId == null && feed.poll.options.length > 0,
  );
  if (polls.length === 0) {
    scrollHome(memberId);
    return;
  }
  const poll = pick(polls);
  const optionId = pick(poll.poll.options).optionId;
  api.vote(memberId, poll.feedId, optionId);
  poll.poll.myOptionId = optionId;
}

const ACTIONS = [
  { weight: 50, run: scrollHome },
  { weight: 20, run: (memberId) => { const feed = knownFeed(memberId); if (feed) api.feedDetail(memberId, feed.feedId); } },
  { weight: 15, run: readComments },
  { weight: 10, run: toggleLike },
  { weight: 3, run: (memberId) => { const feed = knownFeed(memberId); if (feed) api.writeComment(memberId, feed.feedId); } },
  { weight: 1, run: votePoll },
  { weight: 1, run: api.publish },
];
const TOTAL_WEIGHT = ACTIONS.reduce((sum, action) => sum + action.weight, 0);

export function browse() {
  const memberId = memberOfVu();
  let roll = Math.random() * TOTAL_WEIGHT;
  for (const action of ACTIONS) {
    roll -= action.weight;
    if (roll < 0) {
      action.run(memberId);
      return;
    }
  }
}

export function heavyUsers() {
  const memberId = pick(Math.random() < 0.5 ? HEAVY_LIKER_IDS : HEAVY_BLOCKER_IDS);
  api.homeFeeds(memberId);
}

export function publishBurst() {
  api.publish(memberOfVu());
}

function parseDuration(value) {
  const match = /^(\d+)([smh])$/.exec(value);
  const unit = { s: 1, m: 60, h: 3600 }[match[2]];
  return Number(match[1]) * unit;
}
