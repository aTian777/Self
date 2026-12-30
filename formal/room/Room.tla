---- MODULE Room ----
\* Faithful bounded model of server/src/main/kotlin/study/loop/Room.kt
\* CLIP_MS here is a scaled stand-in for Protocol.CLIP_MS (60_000). The control
\* flow and membership math match the Kotlin; absolute millisecond values do not.
EXTENDS Integers, Sequences, FiniteSets, TLC

CONSTANTS Ids, CLIP_MS, MaxNow, MaxVersion
ASSUME CLIP_MS \in Nat /\ CLIP_MS > 0
ASSUME MaxNow \in Nat
ASSUME MaxVersion \in Nat
ASSUME Ids \subseteq STRING

VARIABLES
  members,       \* Seq of member ids in join order
  controllerId,  \* "" or a member id
  rotating,      \* BOOLEAN — fixed for a run via Init choice
  version,       \* Long in Kotlin
  playing,
  startMs,
  anchorMs,
  anchorTime,
  now

vars == <<members, controllerId, rotating, version, playing, startMs, anchorMs, anchorTime, now>>

EndMs == startMs + CLIP_MS

PositionAt(t) ==
  LET elapsed == IF playing THEN IF t - anchorTime < 0 THEN 0 ELSE t - anchorTime ELSE 0
      raw == anchorMs + elapsed
  IN IF raw < startMs THEN startMs
     ELSE IF raw > EndMs THEN EndMs
     ELSE raw

TypeOK ==
  /\ members \in Seq(Ids)
  /\ Len(members) <= Cardinality(Ids)
  /\ \A i, j \in 1..Len(members): i # j => members[i] # members[j]
  /\ controllerId \in Ids \cup {""}
  /\ rotating \in BOOLEAN
  /\ version \in 0..MaxVersion
  /\ playing \in BOOLEAN
  /\ startMs \in {0, CLIP_MS}
  /\ anchorMs \in 0..(2 * CLIP_MS)
  /\ anchorTime \in 0..MaxNow
  /\ now \in 0..MaxNow

ControllerValid ==
  controllerId = "" \/ \E i \in 1..Len(members): members[i] = controllerId

PositionClamped ==
  /\ anchorMs >= startMs /\ anchorMs <= EndMs
  /\ PositionAt(now) >= startMs /\ PositionAt(now) <= EndMs

Init ==
  /\ members = << >>
  /\ controllerId = ""
  /\ rotating \in BOOLEAN
  /\ version = 0
  /\ playing = FALSE
  /\ startMs = 0
  /\ anchorMs = 0
  /\ anchorTime = 0
  /\ now = 0

IndexOf(seq, id) ==
  CHOOSE i \in 1..Len(seq): seq[i] = id

Has(id) == \E i \in 1..Len(members): members[i] = id

\* Room.nextId — uses the full members seq, including a controller about to leave.
NextId ==
  LET order == members
      current == IndexOf(order, controllerId)
  IN order[((current) % Len(order)) + 1]

BumpVersion ==
  IF version < MaxVersion THEN version + 1 ELSE version

Update(newPlaying, newController, newStart, newPosition) ==
  /\ version' = BumpVersion
  /\ playing' = newPlaying
  /\ controllerId' = newController
  /\ startMs' = newStart
  /\ anchorMs' = newPosition
  /\ anchorTime' = now
  /\ UNCHANGED <<members, rotating, now>>

Join(id) ==
  /\ ~Has(id)
  /\ Len(members) < Cardinality(Ids)
  /\ version < MaxVersion
  /\ members' = Append(members, id)
  /\ version' = BumpVersion
  /\ controllerId' = IF controllerId = "" THEN id ELSE controllerId
  /\ UNCHANGED <<rotating, playing, startMs, anchorMs, anchorTime, now>>

Leave(id) ==
  /\ Has(id)
  /\ version < MaxVersion
  /\ LET rest == SelectSeq(members, LAMBDA x: x # id)
    IN IF controllerId = id
       THEN LET next == IF Len(rest) = 0 THEN "" ELSE NextId
                pos == PositionAt(now)
            IN /\ version' = BumpVersion
               /\ playing' = FALSE
               /\ controllerId' = next
               /\ startMs' = startMs
               /\ anchorMs' = pos
               /\ anchorTime' = now
               /\ members' = rest
               /\ UNCHANGED <<rotating, now>>
       ELSE /\ version' = BumpVersion
            /\ members' = rest
            /\ UNCHANGED <<controllerId, rotating, playing, startMs, anchorMs, anchorTime, now>>

ControlPlay(id) ==
  /\ id # ""
  /\ controllerId = id
  /\ version < MaxVersion
  /\ LET pos == IF anchorMs >= EndMs THEN startMs ELSE PositionAt(now)
    IN Update(TRUE, controllerId, startMs, pos)

ControlPause(id) ==
  /\ id # ""
  /\ controllerId = id
  /\ version < MaxVersion
  /\ Update(FALSE, controllerId, startMs, PositionAt(now))

ControlSeek(id, value) ==
  /\ id # ""
  /\ controllerId = id
  /\ version < MaxVersion
  /\ value \in {startMs - 1, startMs, (startMs + EndMs) \div 2, EndMs, EndMs + 1}
  /\ LET clamped ==
         IF value < startMs THEN startMs
         ELSE IF value > EndMs THEN EndMs
         ELSE value
     IN Update(playing, controllerId, startMs, clamped)

ControlClip(id, clip) ==
  /\ id # ""
  /\ controllerId = id
  /\ version < MaxVersion
  /\ clip \in {0, 1}
  /\ LET start == clip * CLIP_MS
    IN Update(FALSE, controllerId, start, start)

ControlPass(id) ==
  /\ id # ""
  /\ controllerId = id
  /\ rotating
  /\ Len(members) >= 2
  /\ version < MaxVersion
  /\ Update(FALSE, NextId, startMs, PositionAt(now))

FinishIfDue ==
  /\ playing
  /\ PositionAt(now) >= EndMs
  /\ version < MaxVersion
  /\ IF rotating /\ Len(members) > 1
     THEN LET nextStart == CLIP_MS - startMs
          IN Update(FALSE, NextId, nextStart, nextStart)
     ELSE Update(FALSE, controllerId, startMs, startMs)

SuspendController(id) ==
  /\ id = controllerId
  /\ playing
  /\ version < MaxVersion
  /\ Update(FALSE, controllerId, startMs, PositionAt(now))

Tick ==
  /\ now < MaxNow
  /\ now' = now + 1
  /\ UNCHANGED <<members, controllerId, rotating, version, playing, startMs, anchorMs, anchorTime>>

Next ==
  \/ \E id \in Ids: Join(id)
  \/ \E id \in Ids: Leave(id)
  \/ \E id \in Ids: ControlPlay(id)
  \/ \E id \in Ids: ControlPause(id)
  \/ \E id \in Ids: \E v \in {startMs - 1, startMs, (startMs + EndMs) \div 2, EndMs, EndMs + 1}: ControlSeek(id, v)
  \/ \E id \in Ids: \E c \in {0, 1}: ControlClip(id, c)
  \/ \E id \in Ids: ControlPass(id)
  \/ FinishIfDue
  \/ \E id \in Ids: SuspendController(id)
  \/ Tick

Spec == Init /\ [][Next]_vars

\* Safety properties (the promises).
Inv == TypeOK /\ ControllerValid /\ PositionClamped

====
