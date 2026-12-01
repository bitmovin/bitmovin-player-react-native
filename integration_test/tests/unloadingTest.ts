import { TestScope } from 'cavy';
import {
  callPlayer,
  callPlayerAndExpectEvent,
  callPlayerAndExpectEvents,
  CatchAllEvent,
  createPlayer,
  DedicatedPropEvent,
  EventBag,
  EventType,
  PlainEvent,
  playWhenReady,
  startPlayerTest,
  waitUntil,
  withPlayer,
} from '../playertesting';
import { Sources } from './helper/Sources';
import { expect } from './helper/Expect';
import { Platform } from 'react-native';

export default (spec: TestScope) => {
  spec.describe('unloading the player', () => {
    spec.it('emits SourceUnloaded event', async () => {
      await startPlayerTest({}, async () => {
        await callPlayerAndExpectEvent((player) => {
          player.load(Sources.artOfMotionHls);
        }, EventType.Ready);
        await callPlayerAndExpectEvent((player) => {
          player.unload();
        }, EventType.SourceUnloaded);
      });
    });

    spec.it('validates SourceUnloaded event properties', async () => {
      await startPlayerTest({}, async () => {
        await callPlayerAndExpectEvent((player) => {
          player.load(Sources.artOfMotionHls);
        }, EventType.Ready);

        const sourceUnloadedEvent = await callPlayerAndExpectEvent((player) => {
          player.unload();
        }, EventType.SourceUnloaded);

        expect(
          sourceUnloadedEvent.name,
          'SourceUnloaded event should have name'
        ).toBeDefined();
        expect(
          sourceUnloadedEvent.name,
          'SourceUnloaded event name should be onSourceUnloaded'
        ).toBe('onSourceUnloaded');
        expect(
          sourceUnloadedEvent.timestamp,
          'SourceUnloaded event should have timestamp'
        ).toBeDefined();
        expect(
          typeof sourceUnloadedEvent.timestamp,
          'timestamp should be a number'
        ).toBe('number');
        expect(
          sourceUnloadedEvent.timestamp,
          'timestamp should be > 0'
        ).toBeGreaterThan(0);
      });
    });

    spec.it('validates player state after unload', async () => {
      const expectedDurationAfterUnload = Platform.OS !== 'android' ? 0 : -1;
      const expectedPausedAfterUnload =
        Platform.OS !== 'android' ? true : false;
      await startPlayerTest({}, async () => {
        await callPlayerAndExpectEvent((player) => {
          player.load(Sources.artOfMotionHls);
        }, EventType.Ready);

        await callPlayerAndExpectEvent((player) => {
          player.unload();
        }, EventType.SourceUnloaded);

        await callPlayer(async (player) => {
          const currentTime = await player.getCurrentTime();
          expect(currentTime, 'Current time should be 0 after unload').toBe(0);

          const duration = await player.getDuration();
          expect(
            duration,
            `Duration should be ${expectedDurationAfterUnload} after unload`
          ).toBe(expectedDurationAfterUnload);

          const isPaused = await player.isPaused();
          expect(isPaused, 'Player should be paused after unload').toBe(
            expectedPausedAfterUnload
          );
        });
      });
    });
  });

  spec.describe('the player activity', () => {
    spec.it(
      'is delivered to the onPlayerActive and onPlayerInactive props',
      async () => {
        await startPlayerTest({}, async () => {
          await callPlayerAndExpectEvents(
            (player) => {
              player.load(Sources.artOfMotionHls);
            },
            EventBag(
              DedicatedPropEvent(EventType.PlayerActive),
              PlainEvent(EventType.Ready)
            )
          );
          await callPlayerAndExpectEvent((player) => {
            player.unload();
          }, DedicatedPropEvent(EventType.PlayerInactive));
        });
      }
    );

    spec.it(
      'is delivered to onEvent as onPlayerActive and onPlayerInactive',
      async () => {
        // Expectations match the event name, so other names time out.
        await startPlayerTest({}, async () => {
          await callPlayerAndExpectEvents(
            (player) => {
              player.load(Sources.artOfMotionHls);
            },
            EventBag(
              CatchAllEvent(EventType.PlayerActive),
              PlainEvent(EventType.Ready)
            )
          );
          await callPlayerAndExpectEvent((player) => {
            player.unload();
          }, CatchAllEvent(EventType.PlayerInactive));
        });
      }
    );
  });

  spec.describe('destroying a player with media controls', () => {
    spec.it(
      'keeps the app running when the player is destroyed right after it is initialized',
      async () => {
        for (let i = 0; i < 5; i++) {
          const player = createPlayer({
            mediaControlConfig: { isEnabled: true },
          });
          await player.initialize();
          player.destroy();
        }

        await withPlayer(async (player) => {
          await player.initialize();
          let isPlaying = false;
          player.on('playing', () => {
            isPlaying = true;
          });
          await playWhenReady(player, () =>
            player.load(Sources.artOfMotionHls)
          );
          expect(
            await waitUntil(() => isPlaying),
            'Playing after destroying the other players'
          ).toBeTruthy();
        });
      }
    );
  });
};
