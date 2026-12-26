@import co.grtk.srcprofit.dto.CostBasisPeriod
@import co.grtk.srcprofit.dto.PositionDto
@import co.grtk.srcprofit.entity.OptionStatus

@import java.time.LocalDate
@import java.util.List
@param List<PositionDto> closedPositions

<div class="pagetitle">
    <h1>Trade History</h1>
    <nav>
        <ol class="breadcrumb">
            <li class="breadcrumb-item"><a href="/">Home</a></li>
            <li class="breadcrumb-item active">Trade History</li>
        </ol>
    </nav>
</div><!-- End Page Title -->

<section class="section dashboard">
    <div class="row">

        <!-- Left side columns -->
        <div class="col-lg-12">
            <div class="row">

                <!-- DataTable Closed Positions-->
                <div class="col-12">
                    <div class="card recent-sales overflow-auto">

                        <div class="card-body">
                            <h5 class="card-title">Closed Positions <span></span></h5>

                            <div class="d-flex flex-wrap gap-2 mb-3">
                                <div id="tradeHistoryPeriod" class="btn-group btn-group-sm" role="group" aria-label="Period">
                                    @for(CostBasisPeriod period : CostBasisPeriod.values())
                                        <%-- an empty data-from means the period has no start --%>
                                        <button type="button" class="btn ${period == CostBasisPeriod.ALL ? "btn-primary" : "btn-outline-primary"}"
                                                data-from="${period.start(LocalDate.now()) == null ? "" : period.start(LocalDate.now()).toString()}">${period.label()}</button>
                                    @endfor
                                </div>
                                <select id="tradeHistoryTicker" class="form-select form-select-sm w-auto" aria-label="Ticker">
                                    <option value="">All tickers</option>
                                    @for(String ticker : closedPositions.stream().map(PositionDto::getTicker).distinct().sorted().toList())
                                        <option value="${ticker}">${ticker}</option>
                                    @endfor
                                </select>
                            </div>

                            <table id="datatableTradeHistory" class="table table-striped">
                                <thead>
                                <tr>
                                    <th scope="col">#</th>
                                    <th scope="col">Code</th>
                                    <th scope="col">Symbol</th>
                                    <th scope="col">TradeDate</th>
                                    <th scope="col">Expiration</th>
                                    <th scope="col">DaysLeft</th>
                                    <th scope="col">Qty</th>
                                    <th scope="col">Value</th>
                                    <th scope="col">BreakEven</th>
                                    <th scope="col">Price</th>
                                    <th scope="col">P&L</th>
                                    <th scope="col">Type</th>
                                    <th scope="col">Status</th>
                                </tr>
                                </thead>
                                <tbody>
                                @for(var option : closedPositions )
                                    <tr style="cursor: pointer;" data-conid="${option.getConid()}" data-ticker="${option.getTicker()}" data-trade-date="${option.getTradeDateString()}">
                                        <td style="color:${option.getColor()};">${option.getId()}</td>
                                        <td style="color:${option.getColor()};text-wrap: nowrap;">${option.getCode()}</td>
                                        <td class="text-uppercase">${option.getTicker()}</td>
                                        <td>${option.getTradeDateString()}</td>
                                        <td>${option.getExpirationDateString()}</td>
                                        <td>${option.getDaysLeft()}</td>
                                        <td>${option.getQuantity()}</td>
                                        <td class="currency-usd">${option.getPositionValue()}</td>
                                        <td class="currency-usd">${option.getBreakEven()}</td>
                                        <td class="currency-usd" data-value="${option.getTradePrice()}">${option.getTradePrice()}</td>

                                        <td class="currency-usd" data-value="${option.getRealizedProfitOrLoss()}">${option.getRealizedProfitOrLoss()}</td>
                                        @if(option.getQuantity() < 0)
                                            <td>${option.getType()} SELL</td>
                                        @else
                                            <td>${option.getType()} BUY</td>
                                        @endif
                                        @if(option.getAssigned())
                                            <td class="badge" style="background-color: #6ea8fe;">ASSIGNED</td>
                                        @elseif(OptionStatus.PENDING.equals(option.getStatus()))
                                            <td class="badge bg-warning">${option.getStatus()}</td>
                                        @elseif(OptionStatus.CLOSED.equals(option.getStatus()))
                                            <td class="badge bg-success">${option.getStatus()}</td>
                                        @else
                                            <td class="badge bg-danger">${option.getStatus()}</td>
                                        @endif
                                    </tr>
                                @endfor
                                </tbody>
                                <tfoot>
                                <tr>
                                    <th></th>
                                    <th></th>
                                    <th class="text-end">Total:</th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                    <th></th>
                                </tr>
                                </tfoot>
                            </table>

                        </div>

                    </div>
                </div>
                <!-- End DataTable Closed Positions -->


            </div>
        </div><!-- End Left side columns -->


    </div>
</section>

<script>
    $( document ).ready(function() {
        console.log( "ready!" );

        $('.currency-usd').each(function () {
            var monetary_value = $(this).text();
            var i = new Intl.NumberFormat('en-US', {
                style: 'currency',
                currency: 'USD',
                maximumFractionDigits: 0
            }).format(monetary_value);
            $(this).text(i);
        });

        function datatable() {
            console.log('datatable init');
            var groupColumnHistory = 2; // Symbol column (0-indexed)

            const tableHistory = new DataTable('#datatableTradeHistory', {
                pageLength: 500,
                perPageSelect: [5, 10, 15, ["All", -1]],
                columnDefs: [{target: 1, visible: false, searchable: false}], // code hidden
                order: [[3, 'desc'], [groupColumnHistory, 'asc']], // TradeDate desc, Symbol asc
                footerCallback: function () {
                    var api = this.api();
                    var usd = new Intl.NumberFormat('en-US', {style: 'currency', currency: 'USD', maximumFractionDigits: 2});

                    // Price, P&L: sum the unrounded values of all filtered rows
                    [9, 10].forEach(function (column) {
                        var total = api.cells(null, column, {search: 'applied'})
                            .nodes()
                            .toArray()
                            .reduce(function (sum, cell) {
                                return sum + Number(cell.dataset.value || 0);
                            }, 0);
                        $(api.column(column).footer()).html('<strong>' + usd.format(total) + '</strong>');
                    });
                },
                drawCallback: function (settings) {
                    var api = this.api();
                    var rows = api.rows({ page: 'current' }).nodes();
                    var last = null;

                    api.column(groupColumnHistory, { page: 'current' })
                        .data()
                        .each(function (group, i) {
                            if (last !== group) {
                                $(rows).eq(i).before(
                                    '<tr class="group"><td colspan="13" style="font-weight:bold; background-color:#d7deea; color:#4154f1; padding:12px 8px; border-top:2px solid #4154f1; border-bottom:2px solid #4154f1;">' +
                                    group +
                                    '</td></tr>'
                                );
                                last = group;
                            }
                        });
                }
            });

            // Latest trade date per contract, so a period never splits an open/close pair
            const lastTradeDates = {};
            tableHistory.rows().nodes().toArray().forEach(function (row) {
                const last = lastTradeDates[row.dataset.conid];
                if (!last || row.dataset.tradeDate > last) {
                    lastTradeDates[row.dataset.conid] = row.dataset.tradeDate;
                }
            });

            // Period and ticker filter, ISO dates compare as strings
            function applyFilters() {
                const from = $('#tradeHistoryPeriod .btn-primary').data('from');
                const ticker = $('#tradeHistoryTicker').val();
                tableHistory.search.fixed('filters', (text, data, index) => {
                    const row = tableHistory.row(index).node();
                    return (!from || lastTradeDates[row.dataset.conid] >= from)
                        && (!ticker || row.dataset.ticker === ticker);
                });
                tableHistory.draw();
            }

            $('#tradeHistoryPeriod button').on('click', function () {
                $(this).addClass('btn-primary').removeClass('btn-outline-primary')
                    .siblings().addClass('btn-outline-primary').removeClass('btn-primary');
                applyFilters();
            });
            $('#tradeHistoryTicker').on('change', applyFilters);

            // Interactive group header click handler
            $('#datatableTradeHistory tbody').on('click', 'tr.group', function () {
                var currentOrder = tableHistory.order()[0];
                if (currentOrder[0] === groupColumnHistory && currentOrder[1] === 'asc') {
                    tableHistory.order([[groupColumnHistory, 'desc']]).draw();
                } else {
                    tableHistory.order([[groupColumnHistory, 'asc']]).draw();
                }
            });

            // Keep existing row click handler - exclude group rows
            $('#datatableTradeHistory tbody').on('click', 'tr:not(.group)', function() {
                const rowData = tableHistory.row(this).data();
                if (!rowData) {
                    return; // "no matching records" row
                }
                const ticker = rowData[2];
                console.log('GET  /getPosition/' + ticker);
                htmx.ajax('GET', '/getPosition/' + ticker, '#main');
            });
        }
        datatable();

        totalSeconds = 0;
    });
</script>
