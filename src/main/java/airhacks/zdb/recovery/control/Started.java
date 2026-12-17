package airhacks.zdb.recovery.control;

/// What a start returns: the running database and a note on how it came up.
public record Started(RunningDatabase running, Note note) {

    public enum Note {
        NEW("new"),
        STOPPED_IN_ORDER("stopped in order"),
        RECOVERED_AFTER_CRASH("recovered after a crash"),
        ALREADY_RUNNING("already running");

        String text;

        Note(String text) {
            this.text = text;
        }

        public String text() {
            return this.text;
        }
    }
}
