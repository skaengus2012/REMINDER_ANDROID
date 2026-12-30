# StateKit

StateKit is the project's MVI store: a `Store<A, S>` holds a `StateFlow<S>`, and actions change it through a
`Reduce` (transitions and effects). This file collects the conventions for writing a new store. The contracts of
each type are in its KDoc; this file links them instead of repeating them.

| Module | What it has |
|--------|-------------|
| `:statekit:core` | `Store`, `Reduce`, `Transition`, `Effect`, `ActionDispatcher`, bootstraps |
| `:statekit:dsl` | `DslReduce { ... }` with `actionScope`, `stateScope`, `transition`, `effect`, `suspendEffect` |
| `:statekit:foundation` | `StoreMaterialScope.createStore`, `StateKitPlugin` (global configuration) |
| `:statekit:androidx-lifecycle` | `retained { ... }`, which keeps a store in the screen's `ViewModelStoreOwner` |
| `:statekit:test` | `reduce.test()` scenarios for reducer tests |

A feature `impl` module gets the first four through the `nlab.android.library.statekit` convention plugin, and
`:statekit:test` as a test dependency.

A typical store: [`HomeScreen`](../feature/home/impl/src/main/kotlin/com/nlab/reminder/feature/home/impl/ui/HomeScreen.kt)
creates it with `retained { createStore(initState, reduce, bootstrap) }`, and
[`HomeReduce`](../feature/home/impl/src/main/kotlin/com/nlab/reminder/feature/home/impl/HomeReduce.kt) defines the
reduce with the DSL.

---

## 1. The model

- **Transition**: `(action, current) -> next state`. Fast and without side effects: no I/O and no writes. It can
  run more than once for one action (the state is set with a compare-and-set loop), so reading outside state is
  fine but changing it is not. Within one action the chain stops at the first transition that changes the state, so
  a second transition for the same action never runs. See
  [`Transition`](core/src/main/kotlin/com/nlab/statekit/reduce/Transition.kt).
- **Effect** (`effect<Action> { }`): runs after the transition, without suspending. Use it for writes that need no
  coroutine, such as putting a value into a `MutableStateFlow`.
- **Suspend effect** (`suspendEffect<Action> { }`): runs in its own coroutine. Use it for repository calls and use
  cases. It can dispatch further actions with `dispatch(...)`.
- Both kinds of effect receive `current` = the state **before** the transition of the same action. A failing
  effect does not stop the other effects of the action. See
  [`Effect`](core/src/main/kotlin/com/nlab/statekit/reduce/Effect.kt).
- **Bootstrap**: actions that the store dispatches by itself, usually a state sync built from repository flows, as
  in `HomeScreen`:
  ```kotlin
  bootstrap = StateSyncFlow(homeEnvironment).collectAsBootstrap(
      started = DeliveryStarted.WhileSubscribed(stopTimeoutMillis = 5_000)
  )
  ```
  `Bootstrap(action)` dispatches one action once. Restart and failure rules are in
  [`DeliveryStarted`](core/src/main/kotlin/com/nlab/statekit/bootstrap/FlowToBootstraps.kt).
- **Two dispatchers**:
  - `Store.dispatch` (the UI's entry point) returns a `Job` that completes after every suspend effect of the action,
    including the chain of actions those effects dispatch. Exceptions are reported when that whole chain ends.
  - The dispatcher an effect receives (`dispatch(...)` inside `suspendEffect`) applies the transition, launches the
    effects and returns **without** waiting for them. Those effects join the store dispatch that started the chain.

  See [`ActionDispatcher.dispatch`](core/src/main/kotlin/com/nlab/statekit/dispatch/ActionDispatcher.kt) and
  [`Store.dispatch`](core/src/main/kotlin/com/nlab/statekit/store/Store.kt).

## 2. Threading and ordering

- **Each store needs a serial dispatcher.** The ordering rules of `Store.dispatch` below (actions of one store start
  one at a time, in the order they were dispatched) hold only on a dispatcher with parallelism 1. The bootstrap rule
  is the exception: it holds on any dispatcher. The dispatcher comes from
  `StoreConfiguration.preferredCoroutineDispatcher`, which the app sets in
  [`StateKitPluginInitializer`](../app/src/main/java/com/nlab/reminder/apps/startup/init/StateKitPluginInitializer.kt).
  Today `master` sets `Dispatchers.Default` (parallel) and `epic/issue601` sets
  `Dispatchers.Default.limitedParallelism(1)`. Write new stores for the serial case, and do not rely on two
  different stores sharing a thread.
- On a serial dispatcher, the non-suspend part of an action (its transition and its `effect`s) finishes before the
  next action of the same store starts. A `suspendEffect` is launched, not run in place: it can start after later
  actions and interleaves with them at its suspension points.
- **A bootstrap does not wait for suspend effects.** Each emission's transition is applied in emission order on any
  dispatcher (see `DeliveryStarted`), and the next emission is dispatched without waiting for the previous one's
  suspend effects. There is no backpressure: a fast stream with slow suspend effects piles them up. (This is the
  behaviour since #1043.)
- **`Store.dispatch` is asynchronous.** The store runs off the main thread, so the state has not changed when
  `dispatch` returns, and an action is dropped if the store's scope is cancelled before the action starts. A write
  that must survive the screen closing (for example a save started as the user leaves) must not go through the
  store. The Compose list on `feature/issue963` saves through `launchScheduleEdit` (#961) and `launchScheduleAdd`
  (#963) in `feature/all/impl/.../AllScheduleEdit.kt` and `AllScheduleAdd.kt`: they start undispatched on the main
  thread and hand the write to the app scope. Such a write is outside the store, so it must report its own failures
  (see section 3).

## 3. Failures become user messages

- A suspend effect must not swallow a failure. Turn it into a `UserMessageException` and throw it; the app's store
  exception handler (`StateKitPluginInitializer`) logs the cause and shows the message.
- For a `Result`, use
  [`getOrThrowMessage`](../core/component/usermessage/src/main/kotlin/com/nlab/reminder/core/component/usermessage/UserMessageResultExtensions.kt):
  `result.getOrThrowMessage { userMessageFactory.createExceptionSource() }`. Home's tag editing does this in
  [`ProcessTagEditTaskUseCase`](../core/component/tag/src/main/kotlin/com/nlab/reminder/core/component/tag/edit/ProcessTagEditTaskUseCase.kt),
  which `HomeReduce` calls from its suspend effects. Inject `UserMessageFactory` into the feature's environment, as
  `AllEnvironment` does in #1050. `getOrThrowMessage` turns any failure in the `Result` into a message, a
  `CancellationException` too, so build the `Result` with
  [`suspendRunCatching`](../core/kotlinx/coroutines/src/main/java/com/nlab/reminder/core/kotlinx/coroutines/ResultExt.kt)
  (it rethrows cancellation), not with `runCatching`.
- For a `ScheduleJobResult` (on `epic/issue601`), report only `Failure`. `Success`, `Cancelled` and `Retrying` are not
  failures for the user, and a `Failure` that carries a `CancellationException` is a cancelled job, so it is not
  reported either. See `throwMessageIfFailure` in `AllReduce` on `feature/issue1039` (#1050).
- If a failed write left the UI showing something that was not saved, restore the state first (see section 4), then
  throw the message.
- A write moved out of the store (section 2) is not covered by the store's exception handler, so a thrown
  `UserMessageException` is not shown. The app scope has no exception handler, so a failure thrown there crashes the
  app. Catch the failure where the write runs, log it, and send the message yourself:
  `userMessageBroadcast.send(userMessageFactory.createMessage(...))`
  ([`UserMessageBroadcast`](../core/component/usermessage-eventbus/src/main/kotlin/com/nlab/reminder/core/component/usermessage/eventbus/UserMessageBroadcast.kt)).
  `launchScheduleAdd` and `launchScheduleEdit` on `feature/issue963` do not do this yet (they still have a `TODO`);
  #1050's decision comment asks for it when the branches are merged.

## 4. `current` in an effect can be stale

`current` is the state before the transition, and a suspend effect keeps it while it suspends. When an effect
writes back into the state, the state may have changed in between (a sync arrived, the user acted). Do not dispatch
an action that sets a whole value computed from `current`. Dispatch a **compare-and-set** action that carries the
value it expects, and let its transition do nothing when the state no longer matches:

- `CompareAndSetTagEditStep(expectedStep, newStep)` in
  [`HomeReduce`](../feature/home/impl/src/main/kotlin/com/nlab/reminder/feature/home/impl/HomeReduce.kt).
- `ScheduleRestoreRequested(prevScheduleResources, prevReplayStamp)` in `AllReduce` on `epic/issue601`: it
  restores the list only when neither the list nor the stamp changed since the effect read them.

## 5. Internal actions

An action that only the reducer or a bootstrap dispatches (a sync result, a compare-and-set, a restore) is an
internal action. Say so in its KDoc ("Internal action, dispatched only by ... The UI does not send it."), and never
dispatch it from UI code. #1045 (Home) and #1051 (All) add this KDoc to the existing internal actions. Internal and
UI actions share one sealed type for now. Do not add an extra action hop where a `transition` and an `effect` on the
same action would do (#1051).

## 6. Confirmation guards read the pre-transition state

For a "confirm" action whose transition clears the confirmation, the effect must check that the confirmation was
present in `current` (the state before that transition) and do nothing otherwise. A second tap then sees the cleared
state and does not run the work twice. Example: `SchedulesDeletionConfirmAnswered` in `AllReduce` on
`epic/issue601`; #1050 adds the same guard to `CleanupConfirmAnswered`.

## 7. `retained { }` keys

[`retained`](androidx-lifecycle/src/main/kotlin/com/nlab/statekit/androidx/lifecycle/store/compose/Retained.kt) keeps a
store until its `ViewModelStoreOwner` is cleared; there is no other removal.

- Call `retained { }` unconditionally at the top level of a screen scoped to a `NavBackStackEntry`.
- Without a key, each call site gets its own store. If the call leaves the composition and comes back (for example
  inside an `if`), a new store is created and the old one stays until the owner is cleared.
- The same key under the same owner returns the same store. Inside a lazy list, use `retained(key = stableId)`, never
  the index.
- All `retained` calls under one owner share one key table, and the stored store is cast without a check. Two
  different stores with equal keys (for example a tag id and a schedule id with the same value) get the same store,
  which fails later with a `ClassCastException`. Namespace the key, for example `retained(key = "tag" to tagId)`.

## 8. Testing with `:statekit:test`

Test the reduce, not the screen. `reduce.test().givenCurrent(state).actionToDispatch(action)` then:

- `.transitionScenario().expectedNextState { ... }` or `.expectedNotChanged()` for transitions
  (`getTransitionResult()` returns the state instead). Pass `dispatchWithEffect = true` when the expected state comes
  from actions the effects dispatch. That store has no exception handler, so a failing effect fails `runTest`: do not
  use it for failure paths.
- `.effectScenario().launchAndGetTrace()` for effects: the trace lists every dispatched action
  (`LaunchedTrace.ActionDispatched`, with the `current` that action saw) and every reported exception
  (`LaunchedTrace.Error`). By default it runs the effects only (`dispatchWithTransition = false`): the actions the
  effects dispatch are recorded but their transitions are not applied. Pass `dispatchWithTransition = true` when an
  effect depends on those transitions. It returns the trace, not the final state.

Run them inside `runTest`. A failure path needs more than the error trace (#901 A1 was a stuck state that error-only
tests missed). Assert both the `LaunchedTrace.Error` and the restore or compare-and-set actions in
`LaunchedTrace.ActionDispatched`, then test those actions' transitions on their own with `transitionScenario()`.
[`HomeReduceKtTest`](../feature/home/impl/src/test/kotlin/com/nlab/reminder/feature/home/impl/HomeReduceKtTest.kt)
does this for tag deletion: `task failed after transitions` checks the dispatched `CompareAndSetTagEditStep` actions,
and the `CAS invoked` tests check their transition.
The scenario builders are in [`statekit/test`](test/src/main/kotlin/com/nlab/statekit/test/reduce).

## 9. Known gaps

- Inside `scope(transformSource = ...)`, a transition's result is compared with the **transformed** `current`, not
  with the store's state, to decide whether it changed the state. When the transform changes the state, a node can
  stop the chain without a real change, or a real change can be lost. No caller transforms the state yet (StateKit's
  own tests only change the action); write a test first if you need it.
