package org.lts.tablens;

record TabGrid(int columns, int rows, int cellWidth, int pages, int page, int start, int end) {
    static TabGrid fit(int width, int height, int count, int naturalWidth, TabOptions options, int requestedPage) {
        width = Math.max(1, width);
        int rowLimit = Math.max(1, height / options.spacing.height);
        int ideal = Math.clamp(naturalWidth, 108, 230);
        int columns = options.columns == 0
                ? Math.min(Math.max(1, width / ideal), Math.max(1, Math.ceilDiv(count, 20)))
                : Math.min(options.columns, Math.max(1, width / 100));
        if (options.columns == 0 && columns * rowLimit < count) {
            columns = Math.min(Math.max(1, width / 116), Math.ceilDiv(count, rowLimit));
        }
        columns = Math.clamp(columns, 1, Math.max(count, 1));
        int capacity = columns * rowLimit;
        int pages = Math.max(1, Math.ceilDiv(count, capacity));
        int page = Math.clamp(requestedPage, 0, pages - 1);
        int start = page * capacity;
        int end = Math.min(count, start + capacity);
        int rows = Math.max(1, Math.ceilDiv(end - start, columns));
        int cellWidth = Math.max(1, Math.min(width / columns, Math.max(ideal, 142)));
        return new TabGrid(columns, rows, cellWidth, pages, page, start, end);
    }
}
