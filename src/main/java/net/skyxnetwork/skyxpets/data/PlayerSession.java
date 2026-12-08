package net.skyxnetwork.skyxpets.data;

import java.util.UUID;

public final class PlayerSession {
   private final UUID playerId;
   private String lastName;
   private volatile PlayerSession.State state = PlayerSession.State.LOADING;
   private PlayerData data;
   private volatile SessionLock lock;
   private boolean dirty;
   private boolean saveInFlight;
   private boolean closing;
   private boolean reloadRequested;
   private boolean loadNoticeSent;
   private boolean loadInFlight;
   private long generation;

   public PlayerSession(UUID playerId, String lastName) {
      this.playerId = playerId;
      this.lastName = lastName;
   }

   public UUID playerId() {
      return this.playerId;
   }

   public String lastName() {
      return this.lastName;
   }

   public void lastName(String lastName) {
      this.lastName = lastName;
   }

   public PlayerSession.State state() {
      return this.state;
   }

   public void state(PlayerSession.State state) {
      this.state = state;
   }

   public PlayerData data() {
      return this.data;
   }

   public void data(PlayerData data) {
      this.data = data;
   }

   public SessionLock lock() {
      return this.lock;
   }

   public void lock(SessionLock lock) {
      this.lock = lock;
   }

   public boolean dirty() {
      return this.dirty;
   }

   public void dirty(boolean dirty) {
      this.dirty = dirty;
   }

   public boolean saveInFlight() {
      return this.saveInFlight;
   }

   public void saveInFlight(boolean saveInFlight) {
      this.saveInFlight = saveInFlight;
   }

   public boolean closing() {
      return this.closing;
   }

   public void closing(boolean closing) {
      this.closing = closing;
   }

   public boolean reloadRequested() {
      return this.reloadRequested;
   }

   public void reloadRequested(boolean reloadRequested) {
      this.reloadRequested = reloadRequested;
   }

   public boolean loadNoticeSent() {
      return this.loadNoticeSent;
   }

   public void loadNoticeSent(boolean loadNoticeSent) {
      this.loadNoticeSent = loadNoticeSent;
   }

   public boolean loadInFlight() {
      return this.loadInFlight;
   }

   public void loadInFlight(boolean loadInFlight) {
      this.loadInFlight = loadInFlight;
   }

   public long generation() {
      return this.generation;
   }

   public long nextGeneration() {
      return ++this.generation;
   }

   public boolean ready() {
      return this.state == PlayerSession.State.READY && this.data != null && this.data.loaded();
   }

   public enum State {
      LOADING,
      READY,
      UNAVAILABLE,
      CLOSING;
   }
}
