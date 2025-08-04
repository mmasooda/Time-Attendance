const redis = require('redis');
const logger = require('./logger');

let client = null;

// Only create Redis client if REDIS_HOST is provided
if (process.env.REDIS_HOST) {
  client = redis.createClient({
    socket: {
      host: process.env.REDIS_HOST || 'localhost',
      port: process.env.REDIS_PORT || 6379,
    },
    password: process.env.REDIS_PASSWORD || undefined,
  });

  client.on('connect', () => {
    logger.info('Connected to Redis');
  });

  client.on('error', (err) => {
    logger.error('Redis error:', err);
  });

  client.connect().catch(logger.error);
} else {
  logger.info('Redis not configured, skipping Redis connection');
}

module.exports = client;