---- MODULE RoomBroken ----
\* Broken variant of Room.kt leave(): when the controller leaves, membership is
\* updated but controllerId is left pointing at the departed member.
\* Used only to prove TLC can catch a real invariant break.
EXTENDS Integers, Sequences, FiniteSets, TLC

CONSTANTS Ids, CLIP_MS, MaxNow, MaxVersion
ASSUME CLIP_MS \in Nat /\ CLIP_MS > 0
ASSUME MaxNow \in Nat
ASSUME MaxVersion \in Nat
ASSUME Ids \subseteq STRING

VARIABLES
  members,
  controllerId,
  rotating,
  version,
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

Has(id) == \E i \in 1..Len(members): members[i] = id
BumpVersion == IF version < MaxVersion THEN version + 1 ELSE version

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

\* BUG vs Room.leave: never transfers controllerId when the controller departs.
Leave(id) ==
  /\ Has(id)
  /\ version < MaxVersion
  /\ members' = SelectSeq(members, LAMBDA x: x # id)
  /\ version' = BumpVersion
  /\ UNCHANGED <<controllerId, rotating, playing, startMs, anchorMs, anchorTime, now>>

ControlPlay(id) ==
  /\ id # ""
  /\ controllerId = id
  /\ version < MaxVersion
  /\ LET pos == IF anchorMs >= EndMs THEN startMs ELSE PositionAt(now)
    IN Update(TRUE, controllerId, startMs, pos)

Tick ==
  /\ now < MaxNow
  /\ now' = now + 1
  /\ UNCHANGED <<members, controllerId, rotating, version, playing, startMs, anchorMs, anchorTime>>

Next ==
  \/ \E id \in Ids: Join(id)
  \/ \E id \in Ids: Leave(id)
  \/ \E id \in Ids: ControlPlay(id)
  \/ Tick

Spec == Init /\ [][Next]_vars

Inv == TypeOK /\ ControllerValid /\ PositionClamped

====
